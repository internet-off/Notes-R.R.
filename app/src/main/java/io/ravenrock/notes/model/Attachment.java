package io.ravenrock.notes.model;

import java.util.Locale;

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

    public boolean isAudio() {
        if (mime != null && mime.toLowerCase(Locale.US).startsWith("audio/")) {
            return true;
        }
        String n = name == null ? "" : name.toLowerCase(Locale.US);
        return n.endsWith(".mp3") || n.endsWith(".m4a") || n.endsWith(".aac")
            || n.endsWith(".ogg") || n.endsWith(".opus") || n.endsWith(".wav")
            || n.endsWith(".flac") || n.endsWith(".amr");
    }

    public boolean isImage() {
        return mime != null && mime.startsWith("image/");
    }

    public boolean isText() {
        if (mime != null && mime.toLowerCase(Locale.US).startsWith("text/")) return true;
        String n = name == null ? "" : name.toLowerCase(Locale.US);
        return n.endsWith(".txt") || n.endsWith(".md") || n.endsWith(".log")
            || n.endsWith(".csv") || n.endsWith(".json") || n.endsWith(".xml");
    }
}
