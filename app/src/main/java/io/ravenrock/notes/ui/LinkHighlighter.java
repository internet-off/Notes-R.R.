package io.ravenrock.notes.ui;

import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.UnderlineSpan;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class LinkHighlighter {
    public static final Pattern HTTP_URL = Pattern.compile("https?://[^\\s<>\"'()\\[\\]]+");

    private LinkHighlighter() {
    }

    public static CharSequence format(String text) {
        String src = text == null ? "" : text;
        SpannableString span = new SpannableString(src);
        Matcher m = HTTP_URL.matcher(src);
        while (m.find()) {
            int start = m.start();
            int end = m.end();
            span.setSpan(new ForegroundColorSpan(0xFFFF7A1A), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            span.setSpan(new UnderlineSpan(), start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return span;
    }
}
