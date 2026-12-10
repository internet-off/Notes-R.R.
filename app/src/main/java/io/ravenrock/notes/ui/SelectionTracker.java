package io.ravenrock.notes.ui;

import java.util.ArrayList;
import java.util.List;

public class SelectionTracker {
    private final List<String> orderedIds = new ArrayList<String>();

    public boolean isActive() {
        return !orderedIds.isEmpty();
    }

    public boolean isSelected(String id) {
        return id != null && orderedIds.contains(id);
    }

    public int orderOf(String id) {
        int idx = orderedIds.indexOf(id);
        return idx < 0 ? 0 : idx + 1;
    }

    public int count() {
        return orderedIds.size();
    }

    public List<String> getOrderedIds() {
        return new ArrayList<String>(orderedIds);
    }

    public void ensureSelected(String id) {
        if (id != null && !orderedIds.contains(id)) {
            orderedIds.add(id);
        }
    }

    public void toggle(String id) {
        if (id == null) {
            return;
        }
        if (!orderedIds.remove(id)) {
            orderedIds.add(id);
        }
    }

    public void selectAll(List<String> ids) {
        for (int i = 0; i < ids.size(); i++) {
            ensureSelected(ids.get(i));
        }
    }

    public void clear() {
        orderedIds.clear();
    }
}
