package io.ravenrock.notes.ui;

import android.content.Context;
import android.view.View;
import android.widget.PopupWindow;

import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Branch;
import io.ravenrock.notes.model.Section;
import io.ravenrock.notes.store.NoteStore;
import io.ravenrock.notes.store.TrashRestore;

public final class BranchDropdown {
    public interface OnPickListener {
        void onPick(String branchId);
    }

    private BranchDropdown() {
    }

    public static PopupWindow show(Context ctx, View anchor, NoteStore store,
            String excludeBranchId, final OnPickListener listener) {
        final List<Branch> items = new ArrayList<Branch>();
        List<String> labels = new ArrayList<String>();
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (excludeBranchId.equals(b.id)) {
                continue;
            }
            Section s = TrashRestore.findSection(store, b.sectionId);
            items.add(b);
            labels.add((s == null ? "" : s.title + " / ") + b.title);
        }
        return RadioDropdown.show(ctx, anchor, labels, 0, new RadioDropdown.OnPickListener() {
            @Override
            public void onPick(int index) {
                if (listener != null) {
                    listener.onPick(items.get(index).id);
                }
            }
        });
    }
}
