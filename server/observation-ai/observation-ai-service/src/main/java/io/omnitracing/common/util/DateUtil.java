package io.omnitracing.common.util;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * 日期工具类
 */
public class DateUtil {

    public static final String DATE_PATTERN_YYYY_MM_DD_HH_MM_SS = "yyyy-MM-dd HH:mm:ss";
    public static final String DATE_PATTERN_YYYYMMDD_HHMMSS = "yyyyMMddHHmmss";

    public static String formatDate(Date date) {
        if (date == null) {
            return "";
        }
        return formatDateByPattern(date, DATE_PATTERN_YYYY_MM_DD_HH_MM_SS);
    }

    public static String formatDateByPattern(Date date, String pattern) {
        if (date == null) {
            return "";
        }
        return new SimpleDateFormat(pattern).format(date);
    }

    public static Date parseDateTime(String dateStr) {
        if (dateStr == null || dateStr.trim().isEmpty()) {
            return null;
        }
        try {
            return new SimpleDateFormat(DATE_PATTERN_YYYY_MM_DD_HH_MM_SS).parse(dateStr);
        } catch (ParseException e) {
            throw new RuntimeException("Failed to parse date: " + dateStr, e);
        }
    }
}
