package io.ravenrock.notes.ui;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;
import android.util.Patterns;

import java.util.regex.Matcher;

public final class LinkHighlighter {
    private LinkHighlighter() {
    }

    public static CharSequence format(String text) {
        String src = text == null ? "" : text;
        SpannableString span = new SpannableString(src);
        Matcher m = Patterns.WEB_URL.matcher(src);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            span.setSpan(new ForegroundColorSpan(0xFFFF7A1A), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return span;
    }
}
