package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import java.util.List;

public class ContextPopup {
    public static class Action {
        public final String id;
        public final String label;
        public final boolean danger;

        public Action(String id, String label, boolean danger) {
            this.id = id;
            this.label = label;
            this.danger = danger;
        }
    }

    public interface OnActionListener {
        void onAction(String actionId);
    }

    private PopupWindow popup;

    public boolean isShowing() {
        return popup != null && popup.isShowing();
    }

    public void dismiss() {
        if (popup != null) {
            if (popup.isShowing()) {
                popup.dismiss();
            }
            popup = null;
        }
    }

    public void show(View anchor, int rawX, int rawY, List<Action> actions, final OnActionListener listener) {
        dismiss();
        if (anchor == null || actions == null || actions.isEmpty()) {
            return;
        }
        Context ctx = anchor.getContext();
        float d = ctx.getResources().getDisplayMetrics().density;
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12141A);
        bg.setStroke(Math.max(1, (int) d), 0xFF222630);
        bg.setCornerRadius(6f * d);
        box.setBackground(bg);

        for (int i = 0; i < actions.size(); i++) {
            final Action item = actions.get(i);
            TextView row = new TextView(ctx);
            row.setText(item.label);
            row.setTextSize(15f);
            row.setTextColor(item.danger ? 0xFFFF5C5C : 0xFFECEEF2);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight((int) (48 * d));
            row.setPadding((int) (16 * d), 0, (int) (20 * d), 0);
            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    dismiss();
                    if (listener != null) {
                        listener.onAction(item.id);
                    }
                }
            });
            box.addView(row, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }

        int spec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED);
        box.measure(spec, spec);
        int w = Math.max(box.getMeasuredWidth(), (int) (180 * d));
        int h = box.getMeasuredHeight();
        DisplayMetrics dm = ctx.getResources().getDisplayMetrics();
        int pad = (int) (8 * d);
        int x = Math.max(pad, Math.min(rawX, dm.widthPixels - w - pad));
        int y = Math.max(pad, Math.min(rawY, dm.heightPixels - h - pad));

        popup = new PopupWindow(box, w, ViewGroup.LayoutParams.WRAP_CONTENT, false);
        popup.setBackgroundDrawable(new ColorDrawable(0x00000000));
        popup.setOutsideTouchable(true);
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y);
    }
}
