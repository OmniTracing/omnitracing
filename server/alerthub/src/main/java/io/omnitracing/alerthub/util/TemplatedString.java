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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Positional placeholder substitution.
 *
 * <p>Used by {@code CacheKey} to build Redis keys from patterns such as
 * {@code "alerthub:http:api/[]"}: each empty pair of enclosing symbols is a placeholder, and
 * {@code format(...)} fills them in order.
 *
 * <p>Replaces the internal {@code legacy internal TemplatedString}, but
 * implements only the enclosed-placeholder path actually used here. The internal class also
 * supported mustache symbols, named parameters, matching and evaluation
 * ({@code evalWith}, {@code match}); none of that had call sites in this module, so none of it
 * is reproduced. Anything needing those features must add them deliberately rather than
 * inherit an untested code path.
 *
 * <p>Argument/placeholder mismatch is an error, not a silent truncation: a Redis key is a
 * lookup key, and quietly producing {@code ".../" } for a two-placeholder pattern would put
 * unrelated records in the same bucket.
 */
public final class TemplatedString<E> {

    private final List<String> literalParts;
    private final int placeholderCount;

    private TemplatedString(List<String> literalParts, int placeholderCount) {
        this.literalParts = literalParts;
        this.placeholderCount = placeholderCount;
    }

    /**
     * Parses {@code pattern}, treating each {@code open + close} pair as one placeholder.
     *
     * @param pattern  the template
     * @param enclose  two-element array: opening and closing symbol
     */
    public static TemplatedString<Map<String, String>> ofStringMap(String pattern, String[] enclose) {
        if (enclose == null || enclose.length != 2) {
            throw new IllegalArgumentException("enclose must be a 2-element array");
        }
        String open = enclose[0];
        String close = enclose[1];
        if (pattern == null || pattern.isEmpty()) {
            return new TemplatedString<>(Collections.singletonList(""), 0);
        }
        List<String> parts = new ArrayList<>();
        int count = 0;
        int cursor = 0;
        while (true) {
            int start = pattern.indexOf(open, cursor);
            if (start < 0) {
                parts.add(pattern.substring(cursor));
                break;
            }
            int end = pattern.indexOf(close, start + open.length());
            if (end < 0) {
                // An unclosed opener is literal text, not a placeholder. Treating it as an
                // error here would make a pattern change a startup failure; keeping it literal
                // preserves the previous rendering.
                parts.add(pattern.substring(cursor));
                break;
            }
            parts.add(pattern.substring(cursor, start));
            count++;
            cursor = end + close.length();
        }
        return new TemplatedString<>(parts, count);
    }

    /** Number of placeholders found in the pattern. */
    public int getPlaceholderCount() {
        return placeholderCount;
    }

    /**
     * Fills placeholders in order.
     *
     * @throws IllegalArgumentException when the argument count differs from the placeholder
     *         count
     */
    public String format(Object... args) {
        int provided = args == null ? 0 : args.length;
        if (provided != placeholderCount) {
            throw new IllegalArgumentException(
                    "Template expects " + placeholderCount + " argument(s) but got " + provided
                            + "; pattern parts=" + literalParts);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < literalParts.size(); i++) {
            sb.append(literalParts.get(i));
            if (i < provided) {
                sb.append(args[i] == null ? "" : args[i]);
            }
        }
        return sb.toString();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < literalParts.size(); i++) {
            sb.append(literalParts.get(i));
            if (i < placeholderCount) {
                sb.append("[]");
            }
        }
        return sb.toString();
    }
}
