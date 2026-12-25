package io.omnitracing.observation.observequeryservice.tool.support;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 时间窗口解析器：支持相对时间快捷参数与绝对秒级时间戳双轨输入
 */
@Component
public class TimeRangeParser {

    private static final Pattern DURATION_PATTERN = Pattern.compile("^(\\d+)([smhd])$");
    private static final long DEFAULT_DURATION_SECONDS = 3600L; // 默认最近 1 小时

    /**
     * 解析时间窗口
     *
     * @param duration  相对时长，如 "15m", "1h", "24h"
     * @param startTime 绝对起始时间戳（秒）
     * @param endTime   绝对结束时间戳（秒）
     * @return 解析后的起止时间范围
     */
    public TimeRange parse(String duration, Long startTime, Long endTime) {
        long now = Instant.now().getEpochSecond();

        // 1. 若显式提供了 startTime
        if (startTime != null && startTime > 0) {
            long resolvedEnd = (endTime != null && endTime > 0) ? endTime : now;
            return new TimeRange(startTime, resolvedEnd);
        }

        // 2. 若提供了相对 duration 参数
        if (duration != null && !duration.trim().isEmpty()) {
            long durationSec = parseDurationToSeconds(duration.trim());
            return new TimeRange(now - durationSec, now);
        }

        // 3. 缺省：默认最近 1 小时
        return new TimeRange(now - DEFAULT_DURATION_SECONDS, now);
    }

    /**
     * 将时长字符串解析为秒数
     */
    public long parseDurationToSeconds(String duration) {
        if (duration == null || duration.trim().isEmpty()) {
            return DEFAULT_DURATION_SECONDS;
        }
        Matcher matcher = DURATION_PATTERN.matcher(duration.trim().toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            return DEFAULT_DURATION_SECONDS;
        }
        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2);
        switch (unit) {
            case "s":
                return amount;
            case "m":
                return amount * 60;
            case "h":
                return amount * 3600;
            case "d":
                return amount * 86400;
            default:
                return DEFAULT_DURATION_SECONDS;
        }
    }
}
