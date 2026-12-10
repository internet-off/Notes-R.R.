package io.ravenrock.notes.store;

import android.content.Context;
import android.content.SharedPreferences;

public final class Prefs {
    private static final String NAME = "notes_prefs";
    private static final String KEY_BUILTIN_VIEWER = "builtin_image_viewer";

    private Prefs() {
    }

    public static boolean useBuiltinImageViewer(Context ctx) {
        SharedPreferences sp = ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE);
        return sp.getBoolean(KEY_BUILTIN_VIEWER, false);
    }

    public static void setBuiltinImageViewer(Context ctx, boolean builtin) {
        ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BUILTIN_VIEWER, builtin)
            .apply();
    }
}
