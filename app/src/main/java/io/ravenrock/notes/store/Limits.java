package io.ravenrock.notes.store;

import android.text.InputFilter;
import android.widget.EditText;

public final class Limits {
    public static final int SECTION_TITLE = 60;
    public static final int SECTION_DESC = 240;
    public static final int BRANCH_TITLE = 80;
    public static final int MAX_ATTACHMENTS = 10;
    public static final int MAX_TEXT_LEN = 4000;

    private Limits() {
    }

    public static void apply(EditText et, int maxLen) {
        if (et != null) {
            et.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLen)});
        }
    }

    public static String clamp(String src, int maxLen) {
        if (src == null) {
            return "";
        }
        String t = src.trim();
        return t.length() <= maxLen ? t : t.substring(0, maxLen).trim();
    }
}
