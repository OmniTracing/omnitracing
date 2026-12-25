package io.omnitracing.alerthub.cache.object;


import java.util.Calendar;
import java.util.regex.Pattern;

import static org.apache.commons.lang3.StringUtils.isBlank;

public class PeriodWindow {

    // 周一至周日，length = 7
    private int[] days;

    // 10:00 精确到分钟
    private String start;

    // 18:00 精确到分钟
    private String end;

    public PeriodWindow(int[] days, String start, String end) {
        this.days = days;
        this.start = start;
        this.end = end;
    }

    public boolean isEffective(long timestamp) {
        if (this.days == null || this.days.length == 0) {
            return false;
        }
        if (!isValidTime(this.start) && !isValidTime(this.end)) {
            return false;
        }

        // 每周第一天为周一
        Calendar calendar = Calendar.getInstance();
        calendar.setFirstDayOfWeek(Calendar.MONDAY);
        calendar.setTimeInMillis(timestamp * 1000);

        int dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) - 1;
        if (dayOfWeek == 0) {
            dayOfWeek = 7;
        }
//        if (dayOfWeek <= days.length && days[dayOfWeek - 1] > 0) {
        if (containsDay(days, dayOfWeek)) {
            String time = String.format("%02d:%02d", calendar.get(Calendar.HOUR_OF_DAY), calendar.get(Calendar.MINUTE));
            return time.compareTo(start) >= 0 && time.compareTo(end) <= 0;
        }
        return false;
    }

    public static boolean isValidTime(String time) {
        if (isBlank(time)) {
            return false;
        }
        String regex = "^([0-1][0-9]|2[0-3]):[0-5][0-9]$";
        return Pattern.matches(regex, time.trim());
    }

    public int[] getDays() {
        return days;
    }

    public void setDays(int[] days) {
        this.days = days;
    }

    public String getStart() {
        return start;
    }

    public void setStart(String start) {
        this.start = start;
    }

    public String getEnd() {
        return end;
    }

    public void setEnd(String end) {
        this.end = end;
    }

    /** Local replacement for {@code org.bouncycastle.util.Arrays.contains}. */
    private static boolean containsDay(int[] values, int target) {
        if (values == null) {
            return false;
        }
        for (int v : values) {
            if (v == target) {
                return true;
            }
        }
        return false;
    }
}
