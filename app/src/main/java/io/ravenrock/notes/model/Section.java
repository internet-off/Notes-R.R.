package io.ravenrock.notes.model;

public class Section {
    public String id;
    public String title;
    public String description;

    public Section(String id, String title, String description) {
        this.id = id;
        this.title = title;
        this.description = description;
    }
}
