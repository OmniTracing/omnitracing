package io.omnitracing.alerthub.util;


import java.math.RoundingMode;
import java.text.NumberFormat;

/**
 * @create 2024/3/29 16:14
 * @description 时间单位换算工具
 */
public class TimeUtils {

    public static String secondsToTime(Double seconds) {
        if (seconds == null || seconds <= 0) {
            return "0ms";
        }
        if (seconds < 1) {
            NumberFormat nf = NumberFormat.getNumberInstance();
            nf.setMaximumFractionDigits(1);
            nf.setRoundingMode(RoundingMode.UP);
            return nf.format(seconds * 1000) + "ms";
        }
        long day = (long) (seconds / 86400);
        long hour = (long) (seconds % 86400 / 3600);
        long minute = (long) (seconds % 3600 / 60);
        long second = (long) (seconds % 60);
        if (day > 0) {
            return day + "d" + hour + "h";
        }
        if (hour > 0) {
            return hour + "h" + minute + "m" + second + "s";
        }
        if (minute > 0) {
            return minute + "m" + second + "s";
        }
        return seconds + "s";
    }
}
