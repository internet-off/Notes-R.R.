package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.model.TrashItem;

public final class TrashOps {
    private TrashOps() {
    }

    public static boolean hasNonEmptyMessages(NoteStore store, String branchId) {
        try {
            List<Message> list = store.loadBranch(branchId);
            for (int i = 0; i < list.size(); i++) {
                if (!list.get(i).isEmpty()) {
                    return true;
                }
            }
            return false;
        } catch (Exception e) {
            return true;
        }
    }

    public static boolean trashSection(NoteStore store, Section s, long nowMs) {
        int idx = store.sections.indexOf(s);
        if (idx < 0) {
            return false;
        }
        List<Branch> owned = new ArrayList<Branch>();
        boolean hasContent = false;
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (s.id.equals(b.sectionId)) {
                owned.add(b);
                if (hasNonEmptyMessages(store, b.id)) {
                    hasContent = true;
                }
            }
        }
        store.sections.remove(idx);
        store.branches.removeAll(owned);
        if (!hasContent) {
            for (int i = 0; i < owned.size(); i++) {
                store.deleteBranchFile(owned.get(i).id);
            }
            return true;
        }
        TrashItem item = new TrashItem(AtomicFileIo.newId(), TrashItem.TYPE_SECTION, s.title, nowMs);
        item.sectionId = s.id;
        item.originalIndex = idx;
        item.section = s;
        item.branches.addAll(owned);
        store.trash.add(0, item);
        return true;
    }

    public static boolean trashBranch(NoteStore store, Branch b, String sectionTitle, long nowMs) {
        int idx = store.branches.indexOf(b);
        if (idx < 0) {
            return false;
        }
        store.branches.remove(idx);
        if (!hasNonEmptyMessages(store, b.id)) {
            store.deleteBranchFile(b.id);
            return true;
        }
        String path = (sectionTitle == null || sectionTitle.isEmpty() ? "Раздел" : sectionTitle)
            + " / " + b.title;
        TrashItem item = new TrashItem(AtomicFileIo.newId(), TrashItem.TYPE_BRANCH, path, nowMs);
        item.sectionId = b.sectionId;
        item.branchId = b.id;
        item.originalIndex = idx;
        item.branch = b;
        store.trash.add(0, item);
        return true;
    }

    public static void trashMessage(NoteStore store, Message m, int idx,
            String sectionId, String branchId, String path, long nowMs) {
        if (m == null || m.isEmpty()) {
            return;
        }
        TrashItem item = new TrashItem(AtomicFileIo.newId(), TrashItem.TYPE_MESSAGE, path, nowMs);
        item.sectionId = sectionId;
        item.branchId = branchId;
        item.originalIndex = idx;
        item.message = m;
        store.trash.add(0, item);
    }

    public static Set<String> collectReferencedAttachmentIds(NoteStore store) {
        Set<String> ids = new HashSet<String>();
        for (int i = 0; i < store.branches.size(); i++) {
            collectFromBranch(store, store.branches.get(i).id, ids);
        }
        for (int i = 0; i < store.trash.size(); i++) {
            TrashItem t = store.trash.get(i);
            if (t.message != null) {
                collectFromMessage(t.message, ids);
            }
            if (t.branch != null) {
                collectFromBranch(store, t.branch.id, ids);
            }
            for (int j = 0; j < t.branches.size(); j++) {
                collectFromBranch(store, t.branches.get(j).id, ids);
            }
        }
        return ids;
    }

    private static void collectFromBranch(NoteStore store, String branchId, Set<String> out) {
        try {
            List<Message> list = store.loadBranch(branchId);
            for (int i = 0; i < list.size(); i++) {
                collectFromMessage(list.get(i), out);
            }
        } catch (Exception ignored) {
        }
    }

    private static void collectFromMessage(Message m, Set<String> out) {
        if (m.attachments == null) {
            return;
        }
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a != null && a.id != null) {
                out.add(a.id);
            }
        }
    }
}
