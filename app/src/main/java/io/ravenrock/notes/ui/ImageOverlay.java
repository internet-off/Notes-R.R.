package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import io.ravenrock.notes.model.Attachment;
import io.ravenrock.notes.store.AttachmentStore;

public class ImageOverlay extends FrameLayout {
    private static final int MAX_SIDE_PX = 1280;
    private final AttachmentStore store;
    private final ImageView imageView;
    private final TextView counterView;
    private final List<Attachment> items = new ArrayList<Attachment>();
    private int index;
    private Bitmap currentBitmap;
    private float downX;

    public ImageOverlay(Context ctx, AttachmentStore store) {
        super(ctx);
        this.store = store;
        setBackgroundColor(0xF20B0C0E);
        setClickable(true);
        setVisibility(GONE);

        imageView = new ImageView(ctx);
        imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        addView(imageView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));

        float d = ctx.getResources().getDisplayMetrics().density;
        counterView = new TextView(ctx);
        counterView.setTextColor(0xFF8F96A3);
        counterView.setTextSize(14f);
        LayoutParams cp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        cp.gravity = Gravity.TOP | Gravity.START;
        cp.leftMargin = (int) (16 * d);
        cp.topMargin = (int) (16 * d);
        addView(counterView, cp);

        TextView closeBtn = new TextView(ctx);
        closeBtn.setText("Закрыть");
        closeBtn.setTextColor(0xFFECEEF2);
        closeBtn.setTextSize(15f);
        closeBtn.setGravity(Gravity.CENTER);
        closeBtn.setMinimumWidth((int) (48 * d));
        closeBtn.setMinimumHeight((int) (48 * d));
        closeBtn.setOnClickListener(new OnClickListener() {
            @Override
            public void onClick(View v) {
                Motion.spring(v);
                hide();
            }
        });
        LayoutParams bp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        bp.gravity = Gravity.TOP | Gravity.END;
        bp.rightMargin = (int) (8 * d);
        bp.topMargin = (int) (4 * d);
        addView(closeBtn, bp);
    }

    public boolean isOpen() {
        return getVisibility() == VISIBLE;
    }

    public void show(List<Attachment> branchImages, int startIndex) {
        items.clear();
        if (branchImages != null) {
            items.addAll(branchImages);
        }
        if (items.isEmpty()) {
            return;
        }
        index = Math.max(0, Math.min(startIndex, items.size() - 1));
        setVisibility(VISIBLE);
        render();
    }

    public void hide() {
        setVisibility(GONE);
        imageView.setImageDrawable(null);
        if (currentBitmap != null && !currentBitmap.isRecycled()) {
            currentBitmap.recycle();
        }
        currentBitmap = null;
    }

    public void step(int delta) {
        if (!isOpen() || items.isEmpty()) {
            return;
        }
        int next = index + delta;
        if (next >= 0 && next < items.size()) {
            index = next;
            render();
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            return true;
        }
        if (ev.getActionMasked() == MotionEvent.ACTION_UP) {
            float dx = ev.getX() - downX;
            int minSwipe = ViewConfiguration.get(getContext()).getScaledTouchSlop() * 4;
            if (dx <= -minSwipe) {
                step(1);
            } else if (dx >= minSwipe) {
                step(-1);
            }
            return true;
        }
        return super.onTouchEvent(ev);
    }

    private void render() {
        if (currentBitmap != null && !currentBitmap.isRecycled()) {
            currentBitmap.recycle();
        }
        File f = store.fileFor(items.get(index).id);
        currentBitmap = decode(f);
        imageView.setImageBitmap(currentBitmap);
        counterView.setText((index + 1) + " / " + items.size());
    }

    private Bitmap decode(File f) {
        if (!f.exists()) {
            return null;
        }
        BitmapFactory.Options b = new BitmapFactory.Options();
        b.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(f.getAbsolutePath(), b);
        if (b.outWidth <= 0 || b.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        int longest = Math.max(b.outWidth, b.outHeight);
        while (longest / sample > MAX_SIDE_PX) {
            sample *= 2;
        }
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(f.getAbsolutePath(), o);
    }
}
