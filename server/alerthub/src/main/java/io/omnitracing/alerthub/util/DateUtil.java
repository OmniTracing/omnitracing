/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

/**
 * Date formatting helpers.
 *
 * <p>This replaces the former internal {@code legacy internal DateUtil},
 * but only the members that alerthub actually used are provided. The internal class
 * carried sixteen pattern constants and a similarly sized method surface; copying it
 * wholesale would import code nobody calls and nobody can verify. Every method below
 * exists because a call site needed it — see the javadoc on each for the caller's
 * contract.
 *
 * <p>Implementation is {@code java.time} based. The internal original used
 * {@code SimpleDateFormat} held in static fields, which is not thread-safe; the
 * date formats below are immutable, so the replacements are safe to share.
 */
public final class DateUtil {

    /** {@code yyyy-MM-dd HH:mm:ss}. */
    public static final String DEFAULT_DATE_TIME_PATTERN = "yyyy-MM-dd HH:mm:ss";

    /** {@code yyyy-MM-dd}. */
    public static final String DEFAULT_DATE_PATTERN = "yyyy-MM-dd";

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern(DEFAULT_DATE_PATTERN);
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern(DEFAULT_DATE_TIME_PATTERN);

    private DateUtil() {
    }

    /**
     * Formats a date as {@code yyyy-MM-dd}.
     *
     * <p>Some callers embed the result in SQL string literals, so the format is a contract,
     * not cosmetics: changing it silently breaks those queries.
     */
    public static String formatDate(Date date) {
        if (date == null) {
            return null;
        }
        return DATE_FMT.format(toLocalDateTime(date));
    }

        /**
     * Adds (or subtracts, with a negative argument) whole days.
     *
     * <p>Preserves the time-of-day component, matching the caller in
     * {@code AlertAggregationServiceImpl} that derives a window by subtracting days
     * from "now" and then takes a second-resolution timestamp.
     */
    public static Date addDay(Date date, int days) {
        if (date == null) {
            return null;
        }
        return toDate(toLocalDateTime(date).plusDays(days));
    }

            /**
     * Returns the current timestamp truncated to second precision.
     *
     * <p>Truncation (not rounding) matches the original: callers compare these values
     * against stored second-granularity ranges, so rounding up would make a window
     * overlap the next one by up to a second.
     */
    public static long getSecondTimestampTwo(Date date) {
        if (date == null) {
            return 0L;
        }
        return date.getTime() / 1000L;
    }

    /** Millisecond timestamp of "now"; kept for callers that embed it in identifiers. */
    public static Date getCurrentDate() {
        return new Date();
    }

        private static LocalDateTime toLocalDateTime(Date date) {
        return LocalDateTime.ofInstant(date.toInstant(), ZoneId.systemDefault());
    }

    private static Date toDate(LocalDateTime ldt) {
        return Date.from(ldt.atZone(ZoneId.systemDefault()).toInstant());
    }

    }
