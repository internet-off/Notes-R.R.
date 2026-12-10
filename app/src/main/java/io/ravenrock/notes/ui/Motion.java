package io.ravenrock.notes.ui;

import android.view.View;

public final class Motion {
    private Motion() {
    }

    public static void spring(final View view) {
        if (view == null) {
            return;
        }
        view.animate().cancel();
        view.animate()
            .scaleX(1.06f)
            .scaleY(1.06f)
            .setDuration(55L)
            .withEndAction(new Runnable() {
                @Override
                public void run() {
                    view.animate()
                        .scaleX(1.0f)
                        .scaleY(1.0f)
                        .setDuration(75L)
                        .start();
                }
            })
            .start();
    }
}
