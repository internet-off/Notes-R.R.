package io.ravenrock.notes.store;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.model.Message;

public final class BatchSender {
    private BatchSender() {
    }

    public static List<Message> buildMessages(String rawText, List<Attachment> files, long now) {
        List<Message> out = new ArrayList<Message>();
        List<String> textChunks = splitText(rawText, Limits.MAX_TEXT_LEN);
        List<List<Attachment>> fileChunks = splitFiles(files, Limits.MAX_ATTACHMENTS);

        int count = Math.max(textChunks.size(), fileChunks.size());
        for (int i = 0; i < count; i++) {
            String t = i < textChunks.size() ? textChunks.get(i) : "";
            List<Attachment> batch = i < fileChunks.size()
                ? fileChunks.get(i) : new ArrayList<Attachment>();
            if (t.isEmpty() && batch.isEmpty()) {
                continue;
            }
            out.add(new Message(AtomicFileIo.newId(), t, now + i, now + i, batch));
        }
        return out;
    }

    public static List<String> splitText(String raw, int maxLen) {
        List<String> parts = new ArrayList<String>();
        if (raw == null) {
            return parts;
        }
        String text = raw.trim();
        while (text.length() > maxLen) {
            int cut = text.lastIndexOf('\n', maxLen);
            if (cut < maxLen / 2) {
                cut = text.lastIndexOf(' ', maxLen);
            }
            if (cut <= 0) {
                cut = maxLen;
            }
            String head = text.substring(0, cut).trim();
            if (!head.isEmpty()) {
                parts.add(head);
            }
            text = text.substring(cut).trim();
        }
        if (!text.isEmpty()) {
            parts.add(text);
        }
        return parts;
    }

    private static List<List<Attachment>> splitFiles(List<Attachment> files, int batchSize) {
        List<List<Attachment>> groups = new ArrayList<List<Attachment>>();
        if (files == null || files.isEmpty()) {
            return groups;
        }
        for (int i = 0; i < files.size(); i += batchSize) {
            int end = Math.min(files.size(), i + batchSize);
            groups.add(new ArrayList<Attachment>(files.subList(i, end)));
        }
        return groups;
    }
}
