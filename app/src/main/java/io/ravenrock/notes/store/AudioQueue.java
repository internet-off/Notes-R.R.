package io.ravenrock.notes.store;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;

public final class AudioQueue {
    public static class Built {
        public final List<AudioTrack> tracks;
        public final int startIndex;

        public Built(List<AudioTrack> tracks, int startIndex) {
            this.tracks = tracks;
            this.startIndex = startIndex;
        }
    }

    private AudioQueue() {
    }

    public static Built buildFromBranch(NoteStore store, AttachmentStore files,
            String startBranchId, String targetAttachmentId) {
        List<AudioTrack> out = new ArrayList<AudioTrack>();
        Set<String> seen = new HashSet<String>();
        int[] start = new int[]{0};

        List<Branch> ordered = new ArrayList<Branch>();
        int pivot = -1;
        for (int i = 0; i < store.branches.size(); i++) {
            if (startBranchId.equals(store.branches.get(i).id)) {
                pivot = i;
                break;
            }
        }
        if (pivot >= 0) {
            for (int k = 0; k < store.branches.size(); k++) {
                ordered.add(store.branches.get((pivot + k) % store.branches.size()));
            }
        } else {
            ordered.addAll(store.branches);
        }

        for (int i = 0; i < ordered.size(); i++) {
            Branch b = ordered.get(i);
            List<Message> msgs;
            try {
                msgs = store.loadBranch(b.id);
            } catch (Exception e) {
                continue;
            }
            String label = branchLabel(store, b);
            for (int mIdx = 0; mIdx < msgs.size(); mIdx++) {
                Message m = msgs.get(mIdx);
                if (m.attachments == null) {
                    continue;
                }
                for (int aIdx = 0; aIdx < m.attachments.size(); aIdx++) {
                    Attachment a = m.attachments.get(aIdx);
                    if (a == null || !a.isAudio()) {
                        continue;
                    }
                    addUnique(files, out, seen, a, b.sectionId, b.id, m.id,
                        label, targetAttachmentId, start);
                }
            }
        }
        return new Built(out, start[0]);
    }

    public static Built buildFromSearch(AttachmentStore files,
            List<SearchEngine.Hit> hits, String targetAttachmentId) {
        List<AudioTrack> out = new ArrayList<AudioTrack>();
        Set<String> seen = new HashSet<String>();
        int[] start = new int[]{0};
        for (int i = 0; i < hits.size(); i++) {
            SearchEngine.Hit h = hits.get(i);
            if (h.attachment == null || !h.attachment.isAudio()) {
                continue;
            }
            addUnique(files, out, seen, h.attachment, h.sectionId, h.branchId,
                h.messageId, h.snippet, targetAttachmentId, start);
        }
        return new Built(out, start[0]);
    }

    private static void addUnique(AttachmentStore files, List<AudioTrack> out,
            Set<String> seen, Attachment a, String secId, String brId,
            String msgId, String label, String targetId, int[] start) {
        File f = files.fileFor(a.id);
        if (!f.exists()) {
            return;
        }
        String nameKey = (a.name == null ? "" : a.name.trim().toLowerCase(Locale.US));
        String sig = nameKey + ":" + f.length();
        if (!seen.add(a.id) || !seen.add(sig)) {
            return;
        }
        if (targetId != null && targetId.equals(a.id)) {
            start[0] = out.size();
        }
        out.add(new AudioTrack(a, secId, brId, msgId, label));
    }

    private static String branchLabel(NoteStore store, Branch b) {
        Section s = TrashRestore.findSection(store, b.sectionId);
        return s == null ? b.title : (s.title + " / " + b.title);
    }
}
