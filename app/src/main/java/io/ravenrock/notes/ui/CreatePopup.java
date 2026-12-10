package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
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
        LinearLayout box = new LinearLayout(ctx);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = UiStyles.dp(ctx, 12);
        box.setPadding(p, p, p, UiStyles.dp(ctx, 8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12141A);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF222630);
        bg.setCornerRadius(UiStyles.dp(ctx, 8));
        box.setBackground(bg);

        final EditText titleIn = UiStyles.makeInput(ctx, titleHint);
        Limits.apply(titleIn, titleLimit);
        box.addView(titleIn);

        final EditText descIn = withDesc ? UiStyles.makeInput(ctx, "Описание") : null;
        if (descIn != null) {
            Limits.apply(descIn, Limits.SECTION_DESC);
            LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dp.topMargin = UiStyles.dp(ctx, 8);
            box.addView(descIn, dp);
        }

        final PopupWindow win = new PopupWindow(box, UiStyles.dp(ctx, 290),
            ViewGroup.LayoutParams.WRAP_CONTENT, true);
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
        TextView ok = UiStyles.makeActionText(ctx, "Создать", 0xFFFF7A1A);
        ok.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                String t = titleIn.getText().toString().trim();
                if (t.isEmpty()) {
                    return;
                }
                String d = descIn == null ? "" : descIn.getText().toString().trim();
                win.dismiss();
                if (listener != null) {
                    listener.onCreate(t, d);
                }
            }
        });
        bar.addView(cancel);
        bar.addView(ok);
        box.addView(bar);
        win.showAtLocation(anchor, Gravity.CENTER, 0, -UiStyles.dp(ctx, 32));
        return win;
    }
}
