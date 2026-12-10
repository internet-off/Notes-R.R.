package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.LayerDrawable;
import android.widget.EditText;

public final class SearchCapsule {
    private SearchCapsule() {
    }

    public static void apply(EditText et) {
        if (et == null) {
            return;
        }
        Context ctx = et.getContext();
        int lineH = Math.max(1, UiStyles.dp(ctx, 1));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{
            new ColorDrawable(0xFF222630),
            new ColorDrawable(0xFF0A0B0D)
        });
        ld.setLayerInset(1, 0, 0, 0, lineH);
        et.setBackground(ld);
        int h = UiStyles.dp(ctx, 8);
        et.setPadding(h, 0, h, lineH);
    }
}
