package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import io.ravenrock.notes.store.Limits;

public final class CreatePopup {
    public interface OnCreateListener {
        void onCreate(String title, String description);
    }

    private CreatePopup() {
    }

    public static PopupWindow show(Context ctx, View anchor, String titleHint,
            int titleLimit, boolean withDesc, final OnCreateListener listener) {
        FrameLayout backdrop = new FrameLayout(ctx);
        backdrop.setBackgroundColor(0x2EFFFFFF);

        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setClickable(true);
        int p = UiStyles.dp(ctx, 14);
        box.setPadding(p, p, p, UiStyles.dp(ctx, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF000000);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0x55FFFFFF);
        bg.setCornerRadius(UiStyles.dp(ctx, 14));
        box.setBackground(bg);

        final EditText titleIn = UiStyles.makeInput(ctx, titleHint);
        Limits.apply(titleIn, titleLimit);
        box.addView(titleIn);

        final EditText descIn = withDesc ? UiStyles.makeInput(ctx, "Описание") : null;
        if (descIn != null) {
            Limits.apply(descIn, Limits.SECTION_DESC);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dp.topMargin = UiStyles.dp(ctx, 10);
            box.addView(descIn, dp);
        }

        final PopupWindow win = new PopupWindow(backdrop,
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, true);
        win.setBackgroundDrawable(new ColorDrawable(0));
        win.setOutsideTouchable(true);
        backdrop.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { win.dismiss(); }
        });

        LinearLayout bar = new LinearLayout(ctx);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.END);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bp.topMargin = UiStyles.dp(ctx, 6);
        TextView cancel = UiStyles.makeActionText(ctx, "Отмена", 0xFF8F96A3);
        cancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { Motion.spring(v); win.dismiss(); }
        });
        TextView ok = UiStyles.makeActionText(ctx, "Создать", 0xFFFF7A1A);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                String t = titleIn.getText().toString().trim();
                if (t.isEmpty()) return;
                String d = descIn == null ? "" : descIn.getText().toString().trim();
                win.dismiss();
                if (listener != null) listener.onCreate(t, d);
            }
        });
        bar.addView(cancel);
        bar.addView(ok);
        box.addView(bar, bp);

        FrameLayout.LayoutParams cp = new FrameLayout.LayoutParams(
            UiStyles.dp(ctx, 290), ViewGroup.LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.CENTER;
        backdrop.addView(box, cp);
        win.showAtLocation(anchor, Gravity.NO_GRAVITY, 0, 0);
        return win;
    }
}
