package io.ravenrock.notes.model;

import java.util.ArrayList;
import java.util.List;

public class TrashItem {
    public static final String TYPE_SECTION = "section";
    public static final String TYPE_BRANCH = "branch";
    public static final String TYPE_MESSAGE = "message";

    public String id;
    public String type;
    public String originPath;
    public long deletedAt;
    public String sectionId;
    public String branchId;
    public int originalIndex;
    public Section section;
    public Branch branch;
    public Message message;
    public List<Branch> branches;

    public TrashItem(String id, String type, String originPath, long deletedAt) {
        this.id = id;
        this.type = type;
        this.originPath = originPath == null ? "" : originPath;
        this.deletedAt = deletedAt;
        this.originalIndex = -1;
        this.branches = new ArrayList<Branch>();
    }
}
