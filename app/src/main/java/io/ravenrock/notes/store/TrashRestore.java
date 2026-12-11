package io.ravenrock.notes.store;

import org.json.JSONException;

import java.io.IOException;
import java.util.List;
import java.util.Set;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;

public final class TrashRestore {
    private TrashRestore() {
    }

    public static Section findSection(NoteStore store, String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (int i = 0; i < store.sections.size(); i++) {
            Section s = store.sections.get(i);
            if (id.equals(s.id)) {
                return s;
            }
        }
        return null;
    }

    public static Branch findBranch(NoteStore store, String id) {
        if (id == null || id.isEmpty()) {
            return null;
        }
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (id.equals(b.id)) {
                return b;
            }
        }
        return null;
    }

    public static void restore(NoteStore store, TrashItem item,
            String overrideSectionId, String overrideBranchId) throws IOException, JSONException {
        if (TrashItem.TYPE_SECTION.equals(item.type) && item.section != null) {
            int pos = clamp(item.originalIndex, store.sections.size());
            store.sections.add(pos, item.section);
            for (int i = 0; i < item.branches.size(); i++) {
                store.branches.add(item.branches.get(i));
            }
            store.trash.remove(item);
            return;
        }
        if (TrashItem.TYPE_BRANCH.equals(item.type) && item.branch != null) {
            String secId = pickOrCreateSection(store,
                overrideSectionId != null ? overrideSectionId : item.branch.sectionId);
            item.branch.sectionId = secId;
            int pos = clamp(item.originalIndex, store.branches.size());
            store.branches.add(pos, item.branch);
            store.trash.remove(item);
            return;
        }
        if (TrashItem.TYPE_MESSAGE.equals(item.type) && item.message != null) {
            String brId = overrideBranchId != null ? overrideBranchId : item.branchId;
            if (findBranch(store, brId) == null) {
                String secId = pickOrCreateSection(store,
                    overrideSectionId != null ? overrideSectionId : item.sectionId);
                String newId = (brId == null || brId.isEmpty()) ? AtomicFileIo.newId() : brId;
                store.branches.add(new Branch(newId, secId, "Восстановленная ветка", false, 0));
                brId = newId;
            }
            List<Message> msgs = store.loadBranch(brId);
            int pos = clamp(item.originalIndex, msgs.size());
            msgs.add(pos, item.message);
            store.saveBranch(brId, msgs);
            store.trash.remove(item);
        }
    }

    public static void purgeItem(NoteStore store, AttachmentStore files, TrashItem item) {
        store.trash.remove(item);
        java.util.List<String> candidateAttIds = new java.util.ArrayList<String>();
        collectItemAttachments(store, item, candidateAttIds);
        if (TrashItem.TYPE_BRANCH.equals(item.type) && item.branch != null) {
            store.deleteBranchFile(item.branch.id);
        } else if (TrashItem.TYPE_SECTION.equals(item.type)) {
            for (int i = 0; i < item.branches.size(); i++) {
                store.deleteBranchFile(item.branches.get(i).id);
            }
        }
        Set<String> refs = TrashOps.collectReferencedAttachmentIds(store);
        for (int i = 0; i < candidateAttIds.size(); i++) {
            files.deleteIfUnused(candidateAttIds.get(i), refs);
        }
    }

    public static void purgeAll(NoteStore store, AttachmentStore files) {
        while (!store.trash.isEmpty()) {
            purgeItem(store, files, store.trash.get(0));
        }
        files.sweepOrphans(TrashOps.collectReferencedAttachmentIds(store));
    }

    private static void collectItemAttachments(NoteStore store, TrashItem item, java.util.List<String> out) {
        if (item.message != null) {
            addMsgAtts(item.message, out);
        }
        if (TrashItem.TYPE_BRANCH.equals(item.type) && item.branch != null) {
            collectBranchAtts(store, item.branch.id, out);
        } else if (TrashItem.TYPE_SECTION.equals(item.type)) {
            for (int i = 0; i < item.branches.size(); i++) {
                collectBranchAtts(store, item.branches.get(i).id, out);
            }
        }
    }

    private static void collectBranchAtts(NoteStore store, String branchId, java.util.List<String> out) {
        try {
            List<Message> msgs = store.loadBranch(branchId);
            for (int i = 0; i < msgs.size(); i++) {
                addMsgAtts(msgs.get(i), out);
            }
        } catch (Exception ignored) {
        }
    }

    private static void addMsgAtts(Message m, java.util.List<String> out) {
        if (m == null || m.attachments == null) return;
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a != null && a.id != null) out.add(a.id);
        }
    }

    private static void purgeUnusedAttachments(NoteStore store, AttachmentStore files, TrashItem item) {
        Set<String> refs = TrashOps.collectReferencedAttachmentIds(store);
        if (item.message != null && item.message.attachments != null) {
            for (int i = 0; i < item.message.attachments.size(); i++) {
                Attachment a = item.message.attachments.get(i);
                if (a != null) {
                    files.deleteIfUnused(a.id, refs);
                }
            }
        }
    }

    private static String pickOrCreateSection(NoteStore store, String sectionId) {
        if (findSection(store, sectionId) != null) {
            return sectionId;
        }
        String newId = (sectionId == null || sectionId.isEmpty()) ? AtomicFileIo.newId() : sectionId;
        store.sections.add(new Section(newId, "Восстановленный раздел", ""));
        return newId;
    }

    private static int clamp(int idx, int size) {
        if (idx < 0 || idx > size) {
            return size;
        }
        return idx;
    }
}
