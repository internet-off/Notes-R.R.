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
        bg.setColor(0xFF1B1F27);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF272B33);
        bg.setCornerRadius(UiStyles.dp(ctx, 24));
        et.setBackground(bg);
        int h = UiStyles.dp(ctx, 14);
        et.setPadding(h, 0, h, 0);
    }
}
