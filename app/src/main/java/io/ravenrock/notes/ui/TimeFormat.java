package io.ravenrock.notes.ui;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

public final class TimeFormat {
    private static final Locale RU = new Locale("ru");

    private TimeFormat() {
    }

    public static String formatMessage(long createdAt, long updatedAt) {
        String base = formatPoint(createdAt);
        if (updatedAt > createdAt) {
            return base + " · ред. " + formatPoint(updatedAt);
        }
        return base;
    }

    public static String formatPoint(long epochMs) {
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.setTimeInMillis(epochMs);
        String pattern;
        if (sameDay(now, target)) {
            pattern = "HH:mm";
        } else if (now.get(Calendar.YEAR) == target.get(Calendar.YEAR)) {
            pattern = "d MMM, HH:mm";
        } else {
            pattern = "dd.MM.yyyy, HH:mm";
        }
        return new SimpleDateFormat(pattern, RU).format(new Date(epochMs));
    }

    private static boolean sameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
            && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }
}
