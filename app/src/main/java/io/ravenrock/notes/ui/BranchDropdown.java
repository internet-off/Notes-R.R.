package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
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

    public static PopupWindow show(final Context ctx, View anchor, NoteStore store,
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
        final int[] chosen = new int[]{0};
        final List<View> dots = new ArrayList<View>();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1B1F27);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF272B33);
        bg.setCornerRadius(UiStyles.dp(ctx, 8));
        box.setBackground(bg);

        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < items.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiStyles.dp(ctx, 48));
            int h = UiStyles.dp(ctx, 12);
            row.setPadding(h, 0, h, 0);
            View dot = new View(ctx);
            int ds = UiStyles.dp(ctx, 18);
            dots.add(dot);
            row.addView(dot, new LinearLayout.LayoutParams(ds, ds));
            TextView tv = new TextView(ctx);
            tv.setText(labels.get(i));
            tv.setTextColor(0xFFECEEF2);
            tv.setTextSize(14f);
            tv.setPadding(UiStyles.dp(ctx, 10), 0, 0, 0);
            row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    chosen[0] = idx;
                    paintDots(ctx, dots, chosen[0]);
                }
            });
            list.addView(row);
        }
        paintDots(ctx, dots, chosen[0]);
        ScrollView scroll = new ScrollView(ctx);
        scroll.addView(list);
        box.addView(scroll, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, UiStyles.dp(ctx, 220)));

        final PopupWindow win = new PopupWindow(box, UiStyles.dp(ctx, 280),
            ViewGroup.LayoutParams.WRAP_CONTENT, false);
        win.setOutsideTouchable(true);
        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.END);
        TextView cancel = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                win.dismiss();
            }
        });
        TextView ok = UiStyles.makeActionText(ctx, "ОК", 0xFFFF7A1A);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                win.dismiss();
                if (listener != null) {
                    listener.onPick(items.get(chosen[0]).id);
                }
            }
        });
        bar.addView(cancel);
        bar.addView(ok);
        box.addView(bar);
        win.showAtLocation(anchor, Gravity.CENTER, 0, -UiStyles.dp(ctx, 24));
        return win;
    }

    private static void paintDots(Context ctx, List<View> dots, int selected) {
        for (int i = 0; i < dots.size(); i++) {
            GradientDrawable d = new GradientDrawable();
            d.setShape(GradientDrawable.OVAL);
            boolean on = i == selected;
            d.setColor(on ? 0xFFFF7A1A : 0x00000000);
            d.setStroke(Math.max(1, UiStyles.dp(ctx, 2)), on ? 0xFFFF7A1A : 0xFF8F96A3);
            dots.get(i).setBackground(d);
        }
    }
}
