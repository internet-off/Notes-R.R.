package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.R;
import io.ravenrock.notes.store.AttachmentStore;

public class ImageOverlay extends LinearLayout {
    public interface OnJumpListener {
        void onJumpToMessage(String messageId);
    }

    private final AttachmentStore files;
    private final ZoomImageView photoView;
    private final TextView titleView;
    private final TextView counterView;
    private final List<BranchImage> items = new ArrayList<BranchImage>();
    private int index;
    private Bitmap currentBmp;
    private OnJumpListener jumpListener;

    public ImageOverlay(Context ctx, AttachmentStore files) {
        super(ctx);
        this.files = files;
        setOrientation(VERTICAL);
        setBackgroundColor(0xFF000000);
        setClickable(true);
        setVisibility(GONE);

        LinearLayout top = new LinearLayout(ctx);
        top.setOrientation(HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackgroundColor(0xFF12141A);
        top.setMinimumHeight(UiStyles.dp(ctx, 52));
        top.setPadding(UiStyles.dp(ctx, 4), 0, UiStyles.dp(ctx, 4), 0);

        ImageView closeBtn = new ImageView(ctx);
        closeBtn.setImageResource(R.drawable.ic_close);
        closeBtn.setScaleType(ImageView.ScaleType.CENTER);
        int sz = UiStyles.dp(ctx, 48);
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                hide();
            }
        });
        top.addView(closeBtn, new LayoutParams(sz, sz));

        LinearLayout info = new LinearLayout(ctx);
        info.setOrientation(VERTICAL);
        titleView = new TextView(ctx);
        titleView.setTextColor(0xFFECEEF2);
        titleView.setTextSize(14f);
        titleView.setSingleLine(true);
        titleView.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        info.addView(titleView);

        counterView = new TextView(ctx);
        counterView.setTextColor(0xFF8F96A3);
        counterView.setTextSize(12f);
        info.addView(counterView);
        top.addView(info, new LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        ImageView jumpBtn = new ImageView(ctx);
        jumpBtn.setImageResource(R.drawable.ic_jump);
        jumpBtn.setScaleType(ImageView.ScaleType.CENTER);
        jumpBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                if (!items.isEmpty() && jumpListener != null) {
                    String msgId = items.get(index).messageId;
                    hide();
                    jumpListener.onJumpToMessage(msgId);
                }
            }
        });
        top.addView(jumpBtn, new LayoutParams(sz, sz));
        addView(top, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        photoView = new ZoomImageView(ctx);
        photoView.setOnSwipeListener(new ZoomImageView.OnSwipeListener() {
            @Override
            public void onSwipe(int delta) {
                step(delta);
            }
        });
        addView(photoView, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
    }

    public void setOnJumpListener(OnJumpListener listener) {
        jumpListener = listener;
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    public void show(List<BranchImage> gallery, int startIndex) {
        if (gallery == null || gallery.isEmpty()) {
            return;
        }
        items.clear();
        items.addAll(gallery);
        index = Math.max(0, Math.min(startIndex, items.size() - 1));
        setVisibility(VISIBLE);
        render();
    }

    public void hide() {
        setVisibility(GONE);
        photoView.setImageBitmap(null);
        if (currentBmp != null && !currentBmp.isRecycled()) {
            currentBmp.recycle();
            currentBmp = null;
        }
    }

    public void step(int delta) {
        if (items.size() <= 1) {
            return;
        }
        index = (index + delta + items.size()) % items.size();
        render();
    }

    private void render() {
        BranchImage bi = items.get(index);
        titleView.setText(bi.attachment.name);
        counterView.setText((index + 1) + " / " + items.size() + " • Сообщение #" + bi.messageNumber);
        if (currentBmp != null && !currentBmp.isRecycled()) {
            currentBmp.recycle();
            currentBmp = null;
        }
        File f = files.fileFor(bi.attachment.id);
        if (f.exists()) {
            currentBmp = decodeBounded(f, 2048);
        }
        photoView.setImageBitmap(currentBmp);
    }

    private static Bitmap decodeBounded(File f, int maxPx) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), bounds);
        int sample = 1;
        while (bounds.outWidth / sample > maxPx || bounds.outHeight / sample > maxPx) {
            sample *= 2;
        }
        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = sample;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), opts);
    }
}
