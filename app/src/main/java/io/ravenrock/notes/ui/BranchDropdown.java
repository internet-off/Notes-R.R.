package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.BaseAdapter;
import android.widget.ListPopupWindow;
import android.widget.TextView;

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

    public static ListPopupWindow show(final Context ctx, View anchor, NoteStore store,
            String excludeBranchId, final OnPickListener listener) {
        final List<Branch> items = new ArrayList<Branch>();
        final List<String> labels = new ArrayList<String>();
        for (int i = 0; i < store.branches.size(); i++) {
            Branch b = store.branches.get(i);
            if (excludeBranchId.equals(b.id)) {
                continue;
            }
            Section s = TrashRestore.findSection(store, b.sectionId);
            items.add(b);
            labels.add((s == null ? "" : s.title + " / ") + b.title);
        }
        if (items.isEmpty()) {
            return null;
        }
        final ListPopupWindow win = new ListPopupWindow(ctx);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1F27);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF272B33);
        bg.setCornerRadius(UiStyles.dp(ctx, 8));
        win.setBackgroundDrawable(bg);
        win.setAnchorView(anchor);
        win.setWidth(UiStyles.dp(ctx, 280));
        win.setModal(true);
        win.setAdapter(new BaseAdapter() {
            @Override
            public int getCount() {
                return labels.size();
            }

            @Override
            public Object getItem(int pos) {
                return labels.get(pos);
            }

            @Override
            public long getItemId(int pos) {
                return pos;
            }

            @Override
            public View getView(int pos, View cv, ViewGroup parent) {
                TextView tv = new TextView(ctx);
                tv.setText(labels.get(pos));
                tv.setTextColor(0xFFECEEF2);
                tv.setTextSize(14f);
                tv.setGravity(Gravity.CENTER_VERTICAL);
                tv.setMinimumHeight(UiStyles.dp(ctx, 48));
                int h = UiStyles.dp(ctx, 14);
                tv.setPadding(h, 0, h, 0);
                return tv;
            }
        });
        win.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override
            public void onItemClick(AdapterView<?> parent, View view, int pos, long id) {
                win.dismiss();
                if (listener != null) {
                    listener.onPick(items.get(pos).id);
                }
            }
        });
        win.show();
        return win;
    }
}
