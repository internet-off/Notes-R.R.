package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Message;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.ui.LinkHighlighter;

public final class SearchEngine {
    public static final String KIND_SECTION = "section";
    public static final String KIND_BRANCH = "branch";
    public static final String KIND_MESSAGE = "message";
    public static final String KIND_PHOTO = "photo";
    public static final String KIND_FILE = "file";
    public static final String KIND_MUSIC = "music";
    public static final String KIND_LINK = "link";

    public static final int TAB_ALL = 0;
    public static final int TAB_PHOTOS = 1;
    public static final int TAB_FILES = 2;
    public static final int TAB_MUSIC = 3;
    public static final int TAB_LINKS = 4;

    private static final Locale RU = new Locale("ru");

    public static class Hit {
        public final String kind;
        public final String sectionId;
        public final String branchId;
        public final String messageId;
        public final String title;
        public final String snippet;
        public final long timestamp;
        public final Attachment attachment;
        public final String linkUrl;

        public Hit(String kind, String sectionId, String branchId, String messageId,
                String title, String snippet, long timestamp,
                Attachment attachment, String linkUrl) {
            this.kind = kind;
            this.sectionId = sectionId;
            this.branchId = branchId;
            this.messageId = messageId;
            this.title = title;
            this.snippet = snippet;
            this.timestamp = timestamp;
            this.attachment = attachment;
            this.linkUrl = linkUrl;
        }
    }

    private SearchEngine() {
    }

    public static List<Hit> search(NoteStore store, String rawQuery,
            String sectionFilterId, int tab) {
        List<Hit> out = new ArrayList<Hit>();
        String q = rawQuery == null ? "" : rawQuery.trim().toLowerCase(RU);

        boolean hasSecFilter = sectionFilterId != null && !sectionFilterId.isEmpty();
        if (tab == TAB_ALL) {
            for (int i = 0; i < store.sections.size(); i++) {
                Section s = store.sections.get(i);
                if (hasSecFilter && !sectionFilterId.equals(s.id)) {
                    continue;
                }
                if (q.isEmpty() || contains(s.title, q) || contains(s.description, q)) {
                    out.add(new Hit(KIND_SECTION, s.id, null, null,
                        s.title, snippet(s.description, q), 0L, null, null));
                }
            }
        }
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (hasSecFilter && !sectionFilterId.equals(b.sectionId)) {
                continue;
            }
            if (tab == TAB_ALL && (q.isEmpty() || contains(b.title, q))) {
                out.add(new Hit(KIND_BRANCH, b.sectionId, b.id, null,
                    b.title, sectionTitle(store, b.sectionId), 0L, null, null));
            }
            scanBranch(store, b, q, tab, out);
        }
        if (tab != TAB_ALL) {
            Collections.sort(out, new Comparator<Hit>() {
                @Override
                public int compare(Hit a, Hit b) {
                    return Long.compare(b.timestamp, a.timestamp);
                }
            });
        }
        return out;
    }

    private static void scanBranch(NoteStore store, Branch b, String q,
            int tab, List<Hit> out) {
        List<Message> msgs;
        try {
            msgs = store.loadBranch(b.id);
        } catch (Exception e) {
            return;
        }
        String path = sectionTitle(store, b.sectionId);
        String prefix = path.isEmpty() ? b.title : (path + " / " + b.title);
        for (int i = 0; i < msgs.size(); i++) {
            Message m = msgs.get(i);
            if (tab == TAB_ALL) {
                String matchedFile = findFileMatch(m, q);
                boolean textHit = !q.isEmpty() && contains(m.text, q);
                if (q.isEmpty() || textHit || matchedFile != null) {
                    String sub = (q.isEmpty() || textHit)
                        ? snippet(m.text, q) : matchedFile;
                    if (sub.isEmpty() && m.attachments != null && !m.attachments.isEmpty()) {
                        sub = m.attachments.get(0).name;
                    }
                    out.add(new Hit(KIND_MESSAGE, b.sectionId, b.id, m.id,
                        b.title, sub, m.createdAt, null, null));
                }
            } else if (tab == TAB_PHOTOS || tab == TAB_FILES || tab == TAB_MUSIC) {
                collectAttachments(b, m, q, tab, prefix, out);
            } else if (tab == TAB_LINKS) {
                collectLinks(b, m, q, prefix, out);
            }
        }
    }

    private static void collectAttachments(Branch b, Message m, String q,
            int tab, String prefix, List<Hit> out) {
        if (m.attachments == null) {
            return;
        }
        for (int i = 0; i < m.attachments.size(); i++) {
            Attachment a = m.attachments.get(i);
            if (a == null) {
                continue;
            }
            if (tab == TAB_PHOTOS && !a.isImage()) {
                continue;
            }
            if (tab == TAB_MUSIC && !a.isAudio()) {
                continue;
            }
            if (tab == TAB_FILES && (a.isImage() || a.isAudio())) {
                continue;
            }
            if (!q.isEmpty() && !contains(a.name, q) && !contains(m.text, q)) {
                continue;
            }
            String kind = tab == TAB_PHOTOS ? KIND_PHOTO : (tab == TAB_MUSIC ? KIND_MUSIC : KIND_FILE);
            out.add(new Hit(kind, b.sectionId, b.id, m.id,
                a.name, prefix, m.createdAt, a, null));
        }
    }

    private static void collectLinks(Branch b, Message m, String q,
            String prefix, List<Hit> out) {
        if (m.text == null || m.text.isEmpty()) {
            return;
        }
        Matcher matcher = LinkHighlighter.HTTP_URL.matcher(m.text);
        while (matcher.find()) {
            String url = matcher.group();
            if (!q.isEmpty() && !contains(url, q) && !contains(m.text, q)) {
                continue;
            }
            out.add(new Hit(KIND_LINK, b.sectionId, b.id, m.id,
                url, prefix, m.createdAt, null, url));
        }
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
        int pos = q.isEmpty() ? 0 : Math.max(0, clean.toLowerCase(RU).indexOf(q));
        int start = Math.max(0, pos - 28);
        int end = Math.min(clean.length(), start + 96);
        return (start > 0 ? "..." : "") + clean.substring(start, end) + (end < clean.length() ? "..." : "");
    }
}
