package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Message;

public final class MessageOps {
    private MessageOps() {
    }

    public static List<Message> pickInOrder(List<Message> all, List<String> orderedIds) {
        List<Message> out = new ArrayList<Message>();
        if (all == null || orderedIds == null) {
            return out;
        }
        for (int i = 0; i < orderedIds.size(); i++) {
            String id = orderedIds.get(i);
            for (int j = 0; j < all.size(); j++) {
                Message m = all.get(j);
                if (id.equals(m.id)) {
                    out.add(m);
                    break;
                }
            }
        }
        return out;
    }

    public static String joinTexts(List<Message> ordered) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < ordered.size(); i++) {
            String t = ordered.get(i).text;
            if (t == null || t.trim().isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append("\n\n");
            }
            sb.append(t);
        }
        return sb.toString();
    }

    public static boolean merge(List<Message> all, List<String> orderedIds, long nowMs) {
        List<Message> picked = pickInOrder(all, orderedIds);
        if (picked.size() < 2) {
            return false;
        }
        Message first = picked.get(0);
        first.text = joinTexts(picked);
        List<Attachment> mergedFiles = new ArrayList<Attachment>();
        for (int i = 0; i < picked.size(); i++) {
            List<Attachment> files = picked.get(i).attachments;
            if (files != null) {
                mergedFiles.addAll(files);
            }
        }
        first.attachments = mergedFiles;
        first.updatedAt = nowMs;
        for (int i = 1; i < picked.size(); i++) {
            all.remove(picked.get(i));
        }
        return true;
    }

    public static List<Message> extract(List<Message> from, List<String> orderedIds) {
        List<Message> picked = pickInOrder(from, orderedIds);
        for (int i = 0; i < picked.size(); i++) {
            from.remove(picked.get(i));
        }
        return picked;
    }
}
