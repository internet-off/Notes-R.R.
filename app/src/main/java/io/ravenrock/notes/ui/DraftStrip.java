package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

import io.ravenrock.notes.model.Attachment;

public final class DraftStrip {
    public interface OnRemoveListener {
        void onRemove(Attachment a);
    }

    private DraftStrip() {
    }

    public static void render(Context ctx, AppHost host, LinearLayout hostBar,
            List<Attachment> files, final OnRemoveListener onRemove) {
        hostBar.removeAllViews();
        if (files == null || files.isEmpty()) {
            hostBar.setVisibility(View.GONE);
            return;
        }
        hostBar.setVisibility(View.VISIBLE);
        HorizontalScrollView scroll = new HorizontalScrollView(ctx);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout row = new LinearLayout(ctx);
        row.setOrientation(LinearLayout.HORIZONTAL);
        int pad = UiStyles.dp(ctx, 8);
        row.setPadding(pad, UiStyles.dp(ctx, 6), pad, 0);

        int boxSz = UiStyles.dp(ctx, 64);
        int gap = UiStyles.dp(ctx, 8);
        for (int i = 0; i < files.size(); i++) {
            final Attachment a = files.get(i);
            FrameLayout tile = new FrameLayout(ctx);
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF12141A);
            bg.setStroke(Math.max(1, UiStyles.dp(ctx, 1)), 0xFF222630);
            bg.setCornerRadius(UiStyles.dp(ctx, 10));
            tile.setBackground(bg);

            if (a.isImage()) {
                ImageView iv = new ImageView(ctx);
                Bitmap bmp = host.images().getThumb(a.id, host.files().fileFor(a.id));
                if (bmp != null) {
                    iv.setImageBitmap(bmp);
                }
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                tile.addView(iv, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                LinearLayout col = new LinearLayout(ctx);
                col.setOrientation(LinearLayout.VERTICAL);
                col.setGravity(Gravity.CENTER);
                int tp = UiStyles.dp(ctx, 5);
                col.setPadding(tp, UiStyles.dp(ctx, 10), tp, tp);
                String ext = "FILE";
                int dot = a.name != null ? a.name.lastIndexOf('.') : -1;
                if (dot >= 0 && dot < a.name.length() - 1) {
                    ext = a.name.substring(dot + 1).toUpperCase(java.util.Locale.US);
                    if (ext.length() > 4) ext = ext.substring(0, 4);
                }
                TextView tag = new TextView(ctx);
                tag.setText(ext);
                tag.setTextColor(0xFFFFFFFF);
                tag.setTextSize(10f);
                tag.setGravity(Gravity.CENTER);
                GradientDrawable tb = new GradientDrawable();
                tb.setColor(a.isAudio() ? 0xFFFF7A1A : 0xFF2B6CB0);
                tb.setCornerRadius(UiStyles.dp(ctx, 5));
                tag.setBackground(tb);
                tag.setPadding(UiStyles.dp(ctx, 5), UiStyles.dp(ctx, 1), UiStyles.dp(ctx, 5), UiStyles.dp(ctx, 1));
                col.addView(tag, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                TextView name = new TextView(ctx);
                name.setText(a.name);
                name.setTextColor(0xFFECEEF2);
                name.setTextSize(10f);
                name.setMaxLines(2);
                name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
                name.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                np.topMargin = UiStyles.dp(ctx, 4);
                col.addView(name, np);
                tile.addView(col, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }

            TextView badge = new TextView(ctx);
            badge.setText("×");
            badge.setTextColor(0xFF000000);
            badge.setTextSize(12f);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bbg = new GradientDrawable();
            bbg.setShape(GradientDrawable.OVAL);
            bbg.setColor(0xFFFF7A1A);
            badge.setBackground(bbg);
            int bsz = UiStyles.dp(ctx, 18);
            FrameLayout.LayoutParams bp = new FrameLayout.LayoutParams(bsz, bsz);
            bp.gravity = Gravity.TOP | Gravity.END;
            bp.topMargin = UiStyles.dp(ctx, 3);
            bp.rightMargin = UiStyles.dp(ctx, 3);
            tile.addView(badge, bp);

            tile.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    Motion.spring(v);
                    if (onRemove != null) {
                        onRemove.onRemove(a);
                    }
                }
            });

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(boxSz, boxSz);
            if (i > 0) {
                lp.leftMargin = gap;
            }
            row.addView(tile, lp);
        }
        scroll.addView(row);
        hostBar.addView(scroll);
    }
}
