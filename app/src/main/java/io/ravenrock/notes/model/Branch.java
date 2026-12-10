package io.ravenrock.notes.model;

public class Branch {
    public String id;
    public String sectionId;
    public String title;
    public boolean pinned;
    public int messageCount;

    public Branch(String id, String sectionId, String title, boolean pinned, int messageCount) {
        this.id = id;
        this.sectionId = sectionId;
        this.title = title;
        this.pinned = pinned;
        this.messageCount = messageCount;
    }
}
