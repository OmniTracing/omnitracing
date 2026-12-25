package io.omnitracing.observation.observequeryservice.tool.support;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TimeRangeParserTest {

    private final TimeRangeParser parser = new TimeRangeParser();

    @Test
    @DisplayName("不传参数时，默认解析为最近 1 小时")
    void defaultToLastOneHourWhenNoArgsProvided() {
        long before = Instant.now().getEpochSecond();
        TimeRange range = parser.parse(null, null, null);
        long after = Instant.now().getEpochSecond();

        assertNotNull(range);
        assertTrue(range.getStartTime() <= before - 3600 + 2);
        assertTrue(range.getEndTime() >= before - 1 && range.getEndTime() <= after + 1);
        assertEquals(3600, range.getDurationSeconds());
    }

    @Test
    @DisplayName("传入快捷 duration（如 15m, 2h）正确推算时间窗口")
    void parseRelativeDurations() {
        TimeRange range15m = parser.parse("15m", null, null);
        assertEquals(900, range15m.getDurationSeconds());

        TimeRange range2h = parser.parse("2h", null, null);
        assertEquals(7200, range2h.getDurationSeconds());

        TimeRange range1d = parser.parse("1d", null, null);
        assertEquals(86400, range1d.getDurationSeconds());
    }

    @Test
    @DisplayName("传入显式起止秒级时间戳时，优先按绝对时间计算")
    void parseAbsoluteTimestamps() {
        long start = 1700000000L;
        long end = 1700003600L;

        TimeRange range = parser.parse(null, start, end);
        assertEquals(start, range.getStartTime());
        assertEquals(end, range.getEndTime());
        assertEquals(3600, range.getDurationSeconds());
    }

    @Test
    @DisplayName("仅传 startTime 未传 endTime 时，endTime 默认为当前时间")
    void defaultEndTimeToNowWhenOnlyStartTimeGiven() {
        long now = Instant.now().getEpochSecond();
        long start = now - 1800;

        TimeRange range = parser.parse(null, start, null);
        assertEquals(start, range.getStartTime());
        assertTrue(range.getEndTime() >= now - 1 && range.getEndTime() <= now + 2);
    }
}
