package io.ravenrock.notes.ui;

import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.AdapterView;
import android.widget.ListView;

public final class EmptySpaceTrigger {
    public interface Listener {
        void onEmptyContext(View v, int rawX, int rawY);
    }

    private EmptySpaceTrigger() {
    }

    public static void bind(final ListView list, final Listener listener) {
        final Handler handler = new Handler(Looper.getMainLooper());
        final int slop = ViewConfiguration.get(list.getContext()).getScaledTouchSlop();
        final int longMs = ViewConfiguration.getLongPressTimeout();

        list.setOnTouchListener(new View.OnTouchListener() {
            private float downX;
            private float downY;
            private int rawX;
            private int rawY;
            private boolean armed;

            private final Runnable fire = new Runnable() {
                @Override
                public void run() {
                    if (armed) {
                        armed = false;
                        listener.onEmptyContext(list, rawX, rawY);
                    }
                }
            };

            @Override
            public boolean onTouch(View v, MotionEvent ev) {
                int action = ev.getActionMasked();
                if (action == MotionEvent.ACTION_DOWN) {
                    int pos = list.pointToPosition((int) ev.getX(), (int) ev.getY());
                    if (pos != AdapterView.INVALID_POSITION) {
                        armed = false;
                        return false;
                    }
                    downX = ev.getX();
                    downY = ev.getY();
                    rawX = (int) ev.getRawX();
                    rawY = (int) ev.getRawY();
                    if ((ev.getButtonState() & MotionEvent.BUTTON_SECONDARY) != 0) {
                        armed = false;
                        listener.onEmptyContext(list, rawX, rawY);
                        return true;
                    }
                    armed = true;
                    handler.postDelayed(fire, longMs);
                    return false;
                }
                if (action == MotionEvent.ACTION_MOVE && armed) {
                    rawX = (int) ev.getRawX();
                    rawY = (int) ev.getRawY();
                    if (Math.abs(ev.getX() - downX) > slop
                            || Math.abs(ev.getY() - downY) > slop) {
                        armed = false;
                        handler.removeCallbacks(fire);
                    }
                } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    armed = false;
                    handler.removeCallbacks(fire);
                }
                return false;
            }
        });
    }
}
