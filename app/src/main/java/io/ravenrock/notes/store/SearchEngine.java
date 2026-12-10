package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;

public final class SearchEngine {
    public static final String KIND_SECTION = "section";
    public static final String KIND_BRANCH = "branch";
    public static final String KIND_MESSAGE = "message";
    private static final Locale RU = new Locale("ru");

    public static class Hit {
        public final String kind;
        public final String sectionId;
        public final String branchId;
        public final String messageId;
        public final String title;
        public final String snippet;

        public Hit(String kind, String sectionId, String branchId,
                String messageId, String title, String snippet) {
            this.kind = kind;
            this.sectionId = sectionId;
            this.branchId = branchId;
            this.messageId = messageId;
            this.title = title;
            this.snippet = snippet;
        }
    }

    private SearchEngine() {
    }

    public static List<Hit> search(NoteStore store, String rawQuery,
            String sectionFilterId, boolean filesOnly) {
        List<Hit> out = new ArrayList<Hit>();
        String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(RU);
        if (q.isEmpty() && !filesOnly) {
            return out;
        }
        boolean hasSecFilter = sectionFilterId != null && !sectionFilterId.isEmpty();
        if (!q.isEmpty() && !filesOnly) {
            for (int i = 0; i < store.sections.size(); i++) {
                Section s = store.sections.get(i);
                if (hasSecFilter && !sectionFilterId.equals(s.id)) {
                    continue;
                }
                if (contains(s.title, q) || contains(s.description, q)) {
                    out.add(new Hit(KIND_SECTION, s.id, null, null, s.title, snippet(s.description, q)));
                }
            }
        }
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (hasSecFilter && !sectionFilterId.equals(b.sectionId)) {
                continue;
            }
            if (!q.isEmpty() && !filesOnly && contains(b.title, q)) {
                out.add(new Hit(KIND_BRANCH, b.sectionId, b.id, null, b.title, sectionTitle(store, b.sectionId)));
            }
            scanBranch(store, b, q, filesOnly, out);
        }
        return out;
    }

    private static void scanBranch(NoteStore store, Branch b, String q,
            boolean filesOnly, List<Hit> out) {
        List<Message> msgs;
        try {
            msgs = store.loadBranch(b.id);
        } catch (Exception e) {
            return;
        }
        if (q.isEmpty() && filesOnly) {
            for (int i = 0; i < msgs.size(); i++) {
                if (hasFiles(msgs.get(i))) {
                    out.add(new Hit(KIND_BRANCH, b.sectionId, b.id, null,
                        b.title, sectionTitle(store, b.sectionId)));
                    return;
                }
            }
            return;
        }
        for (int i = 0; i < msgs.size(); i++) {
            Message m = msgs.get(i);
            if (filesOnly && !hasFiles(m)) {
                continue;
            }
            String matchedFile = findFileMatch(m, q);
            boolean textHit = !q.isEmpty() && contains(m.text, q);
            if (textHit || matchedFile != null) {
                String sub = textHit ? snippet(m.text, q) : matchedFile;
                out.add(new Hit(KIND_MESSAGE, b.sectionId, b.id, m.id, b.title, sub));
            }
        }
    }

    private static boolean hasFiles(Message m) {
        return m.attachments != null && !m.attachments.isEmpty();
    }

    private static String findFileMatch(Message m, String q) {
        if (m.attachments == null || q.isEmpty()) {
            return null;
        }
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a != null && contains(a.name, q)) {
                return a.name;
            }
        }
        return null;
    }

    private static boolean contains(String src, String q) {
        return src != null && src.toLowerCase(RU).contains(q);
    }

    private static String sectionTitle(NoteStore store, String id) {
        Section s = TrashRestore.findSection(store, id);
        return s == null ? "" : s.title;
    }

    private static String snippet(String src, String q) {
        if (src == null) {
            return "";
        }
        String clean = src.replace('\n', ' ').trim();
        if (clean.length() <= 96) {
            return clean;
        }
        int pos = clean.toLowerCase(RU).indexOf(q);
        int start = Math.max(0, pos - 28);
        int end = Math.min(clean.length(), start + 96);
        return (start > 0 ? "..." : "") + clean.substring(start, end) + (end < clean.length() ? "..." : "");
    }
}
