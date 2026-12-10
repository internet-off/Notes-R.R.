package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.EditText;

public final class SearchCapsule {
    private SearchCapsule() {
    }

    public static void apply(View container, EditText et) {
        if (container == null || et == null) {
            return;
        }
        Context ctx = container.getContext();
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12141A);
        bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF222630);
        bg.setCornerRadius(UiStyles.dp(ctx, 24));
        container.setBackground(bg);
        et.setBackground(null);
        et.setPadding(UiStyles.dp(ctx, 16), 0, UiStyles.dp(ctx, 4), 0);
    }
}
