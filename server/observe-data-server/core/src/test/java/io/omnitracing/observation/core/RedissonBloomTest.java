package io.omnitracing.observation.core;

import com.google.common.hash.BloomFilter;
import com.google.common.hash.Funnel;
import org.apache.commons.codec.binary.Hex;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static io.omnitracing.observation.core.utils.TimeUtils.COMPACT_MINUTE_FORMATTER;
import static io.omnitracing.observation.core.utils.TimeUtils.SHANGHAI;
import static org.junit.jupiter.api.Assertions.*;

/**
 * Offline unit tests for local BloomFilter serialization and minute-bucket expiry calculation.
 */
class RedissonBloomTest {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Funnel<String> TRACE_ID_HEX_FUNNEL =
            (from, sink) -> sink.putBytes(hexTraceId(from));

    @Test
    void localBloomSerializationRoundTrip() throws IOException {
        int count = 200;
        List<String> sampled = generateTraceIds(count);
        List<String> unseen = generateTraceIds(count);

        BloomFilter<String> filter = BloomFilter.create(TRACE_ID_HEX_FUNNEL, 1000, 0.0005);
        sampled.forEach(filter::put);

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        filter.writeTo(baos);

        BloomFilter<String> restored;
        try (ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray())) {
            restored = BloomFilter.readFrom(bais, TRACE_ID_HEX_FUNNEL);
        }

        for (String id : sampled) {
            assertTrue(restored.mightContain(id));
        }
        long falsePositives = unseen.stream().filter(restored::mightContain).count();
        assertTrue(falsePositives < 5);
    }

    @Test
    void calcExpireDurationReturnsZeroForExpiredBucket() {
        assertEquals(Duration.ZERO, calcExpireDuration("202001010000"));
        String future = ZonedDateTime.now(SHANGHAI).plusMinutes(5).format(COMPACT_MINUTE_FORMATTER);
        assertTrue(calcExpireDuration(future).getSeconds() > 0);
    }

    @Test
    void generateTraceIdProduces32HexChars() {
        String traceId = generateTraceId();
        assertEquals(32, traceId.length());
        assertEquals(16, hexTraceId(traceId).length);
    }

    private static List<String> generateTraceIds(int count) {
        List<String> result = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            result.add(generateTraceId());
        }
        return result;
    }

    private static String generateTraceId() {
        byte[] bytes = new byte[16];
        RANDOM.nextBytes(bytes);
        return Hex.encodeHexString(bytes);
    }

    private static byte[] hexTraceId(String traceId) {
        try {
            return Hex.decodeHex(traceId);
        } catch (Exception e) {
            return new byte[0];
        }
    }

    private static Duration calcExpireDuration(String minuteKey) {
        ZonedDateTime expireAt = LocalDateTime.parse(minuteKey, COMPACT_MINUTE_FORMATTER)
                .atZone(SHANGHAI)
                .plusMinutes(10);
        Duration duration = Duration.between(ZonedDateTime.now(SHANGHAI), expireAt);
        return duration.isNegative() ? Duration.ZERO : duration;
    }
}
