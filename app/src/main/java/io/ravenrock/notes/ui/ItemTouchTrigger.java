package io.ravenrock.notes.ui;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;

public final class ItemTouchTrigger {
    public interface Listener {
        void onTap(View v);
        void onContext(View v, int rawX, int rawY);
    }

    private ItemTouchTrigger() {
    }

    public static void bind(View target, final Listener listener) {
        final Handler handler = new Handler(Looper.getMainLooper());
        final int slop = ViewConfiguration.get(target.getContext()).getScaledTouchSlop();
        final int longMs = ViewConfiguration.getLongPressTimeout();

        target.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int lastRawX;
            private int lastRawY;
            private boolean longFired;
            private boolean canceled;
            private View pressedView;

            private final Runnable fireLong = new Runnable() {
                @Override
                public void run() {
                    if (!canceled && pressedView != null) {
                        longFired = true;
                        listener.onContext(pressedView, lastRawX, lastRawY);
                    }
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    pressedView = v;
                    downX = ev.getX();
                    downY = ev.getY();
                    lastRawX = (int) ev.getRawX();
                    lastRawY = (int) ev.getRawY();
                    longFired = false;
                    canceled = false;
                    if ((ev.getButtonState() & MotionEvent.BUTTON_SECONDARY) != 0) {
                        longFired = true;
                        listener.onContext(v, lastRawX, lastRawY);
                        return true;
                    }
                    handler.postDelayed(fireLong, longMs);
                    return true;
                }
                if (action == MotionEvent.ACTION_MOVE) {
                    lastRawX = (int) ev.getRawX();
                    lastRawY = (int) ev.getRawY();
                    if (!canceled && (Math.abs(ev.getX() - downX) > slop
                            || Math.abs(ev.getY() - downY) > slop)) {
                        canceled = true;
                        handler.removeCallbacks(fireLong);
                    }
                    return false;
                }
                if (action == MotionEvent.ACTION_UP) {
                    handler.removeCallbacks(fireLong);
                    if (!canceled && !longFired) {
                        listener.onTap(v);
                    }
                    return true;
                }
                if (action == MotionEvent.ACTION_CANCEL) {
                    canceled = true;
                    handler.removeCallbacks(fireLong);
                }
                return false;
            }
        });
    }
}
