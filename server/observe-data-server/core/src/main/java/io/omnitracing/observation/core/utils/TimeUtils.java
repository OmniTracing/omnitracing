package io.omnitracing.observation.core.utils;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;

/**
 * @create 2025/12/30 15:55
 * @description TODO
 */
@Component
public class TimeUtils {
    public static final DateTimeFormatter COMPACT_MINUTE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmm");

    public static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    public static String getFormatTime(long time) {
        ZonedDateTime zdt = Instant.ofEpochMilli(time).atZone(SHANGHAI);
        return zdt.format(COMPACT_MINUTE_FORMATTER);
    }
}
