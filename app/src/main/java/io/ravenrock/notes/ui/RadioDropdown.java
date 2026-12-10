package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public final class RadioDropdown {
    public interface OnPickListener {
        void onPick(int index);
    }

    private RadioDropdown() {
    }

    public static PopupWindow show(final Context ctx, View anchor, List<String> labels,
            int initialIndex, final OnPickListener listener) {
        if (labels == null || labels.isEmpty()) {
            return null;
        }
        final int[] chosen = new int[]{
            initialIndex >= 0 && initialIndex < labels.size() ? initialIndex : 0
        };
        final List<View> dots = new ArrayList<View>();
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF161922);
        bg.setStroke(Math.max(2, UiStyles.dp(ctx, 2)), 0xFF3E4656);
        bg.setCornerRadius(UiStyles.dp(ctx, 14));
        box.setBackground(bg);

        TextView hdr = new TextView(ctx);
        hdr.setText("Выбор ветки");
        hdr.setTextColor(0xFFFF7A1A);
        hdr.setTextSize(14f);
        int hp = UiStyles.dp(ctx, 14);
        hdr.setPadding(hp, UiStyles.dp(ctx, 12), hp, UiStyles.dp(ctx, 10));
        box.addView(hdr);

        View topSep = new View(ctx);
        topSep.setBackgroundColor(0xFF282E3B);
        box.addView(topSep, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiStyles.dp(ctx, 1))));

        LinearLayout list = new LinearLayout(ctx);
        list.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < labels.size(); i++) {
            final int idx = i;
            LinearLayout row = new LinearLayout(ctx);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(UiStyles.dp(ctx, 48));
            int h = UiStyles.dp(ctx, 14);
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

        View botSep = new View(ctx);
        botSep.setBackgroundColor(0xFF282E3B);
        box.addView(botSep, new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, UiStyles.dp(ctx, 1))));

        final PopupWindow win = new PopupWindow(box, UiStyles.dp(ctx, 290),
            ViewGroup.LayoutParams.WRAP_CONTENT, true);
        win.setOutsideTouchable(true);
        win.setElevation(UiStyles.dp(ctx, 18));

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
                    listener.onPick(chosen[0]);
                }
            }
        });
        bar.addView(cancel);
        bar.addView(ok);
        box.addView(bar);

        win.showAtLocation(anchor, Gravity.CENTER, 0, -UiStyles.dp(ctx, 16));
        View container = win.getContentView().getRootView();
        WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
        if (wm != null && container != null && container.getLayoutParams() instanceof WindowManager.LayoutParams) {
            WindowManager.LayoutParams p = (WindowManager.LayoutParams) container.getLayoutParams();
            p.flags |= WindowManager.LayoutParams.FLAG_DIM_BEHIND;
            p.dimAmount = 0.78f;
            wm.updateViewLayout(container, p);
        }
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
