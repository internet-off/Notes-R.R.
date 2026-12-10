package io.ravenrock.notes.model;

public class Attachment {
    public String id;
    public String name;
    public String mime;
    public long size;

    public Attachment(String id, String name, String mime, long size) {
        this.id = id;
        this.name = name;
        this.mime = mime;
        this.size = size;
    }

    public boolean isImage() {
        return mime != null && mime.startsWith("image/");
    }
}
