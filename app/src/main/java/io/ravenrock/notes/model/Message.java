package io.ravenrock.notes.model;

import java.util.ArrayList;
import java.util.List;

public class Message {
    public String id;
    public String text;
    public long createdAt;
    public long updatedAt;
    public List<Attachment> attachments;

    public Message(String id, String text, long createdAt, long updatedAt, List<Attachment> attachments) {
        this.id = id;
        this.text = text == null ? "" : text;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.attachments = attachments == null ? new ArrayList<Attachment>() : attachments;
    }

    public boolean isEdited() {
        return updatedAt > createdAt;
    }

    public boolean isEmpty() {
        boolean noText = text == null || text.trim().isEmpty();
        boolean noFiles = attachments == null || attachments.isEmpty();
        return noText && noFiles;
    }
}
