package io.ravenrock.notes.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Matrix;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.ViewConfiguration;
import android.widget.ImageView;

public class ZoomImageView extends ImageView {
    public interface OnSwipeListener {
        void onSwipe(int delta);
    }

    private final Matrix matrix = new Matrix();
    private final float[] values = new float[9];
    private final ScaleGestureDetector scaleDet;
    private final GestureDetector tapDet;
    private final int swipeSlop;
    private float baseScale = 1f;
    private float userScale = 1f;
    private float lastX;
    private float lastY;
    private float downX;
    private boolean dragging;
    private OnSwipeListener swipeListener;

    public ZoomImageView(Context ctx) {
        super(ctx);
        setScaleType(ScaleType.MATRIX);
        swipeSlop = ViewConfiguration.get(ctx).getScaledTouchSlop() * 3;
        scaleDet = new ScaleGestureDetector(ctx, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(ScaleGestureDetector d) {
                float next = Math.max(1f, Math.min(4f, userScale * d.getScaleFactor()));
                float factor = next / userScale;
                userScale = next;
                matrix.postScale(factor, factor, d.getFocusX(), d.getFocusY());
                clampAndApply();
                return true;
            }
        });
        tapDet = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onDoubleTap(MotionEvent e) {
                if (userScale > 1.05f) {
                    fitCenter();
                } else {
                    float factor = 2.5f / userScale;
                    userScale = 2.5f;
                    matrix.postScale(factor, factor, e.getX(), e.getY());
                    clampAndApply();
                }
                return true;
            }
        });
    }

    public void setOnSwipeListener(OnSwipeListener l) {
        swipeListener = l;
    }

    @Override
    public void setImageBitmap(Bitmap bm) {
        super.setImageBitmap(bm);
        post(new Runnable() {
            @Override
            public void run() {
                fitCenter();
            }
        });
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        fitCenter();
    }

    public void fitCenter() {
        userScale = 1f;
        matrix.reset();
        if (getDrawable() == null || getWidth() <= 0 || getHeight() <= 0) {
            setImageMatrix(matrix);
            return;
        }
        float dw = getDrawable().getIntrinsicWidth();
        float dh = getDrawable().getIntrinsicHeight();
        if (dw <= 0 || dh <= 0) {
            return;
        }
        baseScale = Math.min(getWidth() / dw, getHeight() / dh);
        float dx = (getWidth() - dw * baseScale) * 0.5f;
        float dy = (getHeight() - dh * baseScale) * 0.5f;
        matrix.postScale(baseScale, baseScale);
        matrix.postTranslate(dx, dy);
        setImageMatrix(matrix);
    }

    private void clampAndApply() {
        if (getDrawable() == null) {
            return;
        }
        matrix.getValues(values);
        float curScale = values[Matrix.MSCALE_X];
        float dw = getDrawable().getIntrinsicWidth() * curScale;
        float dh = getDrawable().getIntrinsicHeight() * curScale;
        float tx = values[Matrix.MTRANS_X];
        float ty = values[Matrix.MTRANS_Y];
        float fixX = dw <= getWidth() ? (getWidth() - dw) * 0.5f - tx
            : Math.max(getWidth() - dw, Math.min(0f, tx)) - tx;
        float fixY = dh <= getHeight() ? (getHeight() - dh) * 0.5f - ty
            : Math.max(getHeight() - dh, Math.min(0f, ty)) - ty;
        matrix.postTranslate(fixX, fixY);
        setImageMatrix(matrix);
    }

    @Override
    public boolean onTouchEvent(MotionEvent ev) {
        scaleDet.onTouchEvent(ev);
        tapDet.onTouchEvent(ev);
        int act = ev.getActionMasked();
        if (act == MotionEvent.ACTION_DOWN) {
            downX = ev.getX();
            lastX = ev.getX();
            lastY = ev.getY();
            dragging = true;
        } else if (act == MotionEvent.ACTION_MOVE && dragging && !scaleDet.isInProgress()) {
            if (userScale > 1.05f) {
                matrix.postTranslate(ev.getX() - lastX, ev.getY() - lastY);
                clampAndApply();
            }
            lastX = ev.getX();
            lastY = ev.getY();
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_CANCEL) {
            if (dragging && userScale <= 1.05f && swipeListener != null) {
                float dx = ev.getX() - downX;
                if (Math.abs(dx) > swipeSlop) {
                    swipeListener.onSwipe(dx < 0 ? 1 : -1);
                }
            }
            dragging = false;
        }
        return true;
    }
}
