package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.widget.EditText;

public final class SearchCapsule {
    private SearchCapsule() {
    }

    public static void apply(EditText et) {
        if (et == null) {
            return;
        }
        Context ctx = et.getContext();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12141A);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF222630);
        bg.setCornerRadius(UiStyles.dp(ctx, 24));
        et.setBackground(bg);
        int h = UiStyles.dp(ctx, 16);
        et.setPadding(h, 0, h, 0);
    }
}
