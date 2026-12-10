package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.AbsListView;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;

public final class UiStyles {
    private UiStyles() {
    }

    public static int dp(Context ctx, int value) {
        return Math.round(value * ctx.getResources().getDisplayMetrics().density);
    }

    public static void styleCard(View v, Context ctx, boolean selected) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(selected ? 0x1FFFFFFF : 0xFF0A0A0A);
        d.setStroke(Math.max(1, dp(ctx, 1)), selected ? 0x66FFFFFF : 0xFF262626);
        d.setCornerRadius(dp(ctx, 6));
        v.setBackground(d);
    }

    public static void styleOrderBadge(TextView badge, Context ctx, int order) {
        if (order <= 0) {
            badge.setVisibility(View.GONE);
            return;
        }
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFFFF7A1A);
        d.setCornerRadius(dp(ctx, 10));
        badge.setBackground(d);
        badge.setText(String.valueOf(order));
        badge.setTextColor(0xFF000000);
        badge.setTextSize(12f);
        badge.setGravity(Gravity.CENTER);
        badge.setVisibility(View.VISIBLE);
    }

    public static TextView makeActionText(Context ctx, String label, int color) {
        TextView tv = new TextView(ctx);
        tv.setText(label);
        tv.setTextColor(color);
        tv.setTextSize(14f);
        tv.setGravity(Gravity.CENTER);
        tv.setMinimumWidth(dp(ctx, 48));
        tv.setMinimumHeight(dp(ctx, 48));
        tv.setPadding(dp(ctx, 10), 0, dp(ctx, 10), 0);
        return tv;
    }

    public static EditText makeInput(Context ctx, String hint) {
        EditText et = new EditText(ctx);
        et.setHint(hint);
        et.setHintTextColor(0xFF8F96A3);
        et.setTextColor(0xFFECEEF2);
        et.setTextSize(15f);
        int lineH = Math.max(1, dp(ctx, 1));
        LayerDrawable ld = new LayerDrawable(new Drawable[]{
            new ColorDrawable(0xFF1A1A1A),
            new ColorDrawable(0x00000000)
        });
        ld.setLayerInset(1, 0, 0, 0, lineH);
        et.setBackground(ld);
        int p = dp(ctx, 8);
        et.setPadding(p, p, p, p);
        return et;
    }

    public static ListView makeListView(Context ctx, final ContextPopup popup) {
        ListView lv = new ListView(ctx);
        lv.setTranscriptMode(AbsListView.TRANSCRIPT_MODE_DISABLED);
        lv.setSelector(new ColorDrawable(0));
        lv.setCacheColorHint(0);
        lv.setDivider(null);
        lv.setDividerHeight(dp(ctx, 8));
        lv.setClipToPadding(false);
        int p = dp(ctx, 12);
        lv.setPadding(p, p, p, p);
        lv.setOnScrollListener(new AbsListView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(AbsListView view, int state) {
                if (state != SCROLL_STATE_IDLE && popup != null) {
                    popup.dismiss();
                }
            }

            @Override
            public void onScroll(AbsListView view, int first, int visible, int total) {
            }
        });
        return lv;
    }
}
