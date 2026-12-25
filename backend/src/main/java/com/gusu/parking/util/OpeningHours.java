package com.gusu.parking.util;

import java.time.LocalTime;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 解析形如 07:00-22:00 或 00:00-24:00 的当日开放时段。 */
public final class OpeningHours {
    private static final Pattern RANGE = Pattern.compile("^((?:[01]\\d|2[0-3]):[0-5]\\d)-((?:[01]\\d|2[0-3]):[0-5]\\d|24:00)$");

    private OpeningHours() {
    }

    public static boolean isWellFormed(String text) {
        if (text == null) {
            return false;
        }
        Matcher matcher = RANGE.matcher(text);
        if (!matcher.matches()) {
            return false;
        }
        // 仅支持当日营业时段，结束时间必须晚于开始时间（24:00 表示到当日结束）。
        return minutes(matcher.group(2)) > minutes(matcher.group(1));
    }

    public static boolean isOpenAtHour(String text, int hour) {
        if (!isWellFormed(text)) {
            return false;
        }
        Matcher m = RANGE.matcher(text);
        m.matches();
        int start = minutes(m.group(1));
        int end = minutes(m.group(2));
        int point = hour * 60;
        return point >= start && point < end;
    }

    public static boolean isOpenAtTime(String text, LocalTime time) {
        if (!isWellFormed(text) || time == null) {
            return false;
        }
        Matcher m = RANGE.matcher(text);
        m.matches();
        int point = time.getHour() * 60 + time.getMinute();
        return point >= minutes(m.group(1)) && point < minutes(m.group(2));
    }

    private static int minutes(String hhmm) {
        if ("24:00".equals(hhmm)) {
            return 24 * 60;
        }
        return Integer.parseInt(hhmm.substring(0, 2)) * 60 + Integer.parseInt(hhmm.substring(3, 5));
    }
}
