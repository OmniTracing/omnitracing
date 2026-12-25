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

import org.springframework.beans.BeanUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Shallow bean-to-bean copying.
 *
 * <p>Replaces the internal {@code legacy internal BeanConvertUtils}. The
 * behaviour here is intentionally identical, because this is a data-mapping utility used
 * on request/response paths: the original was verified (bytecode-level) to do exactly
 * {@code newInstance(target)} followed by {@code Spring BeanUtils.copyProperties}, and
 * that is what is done here. No extra field-copying semantics were invented.
 *
 * <p>Consequence worth knowing when using it: copying is <em>shallow</em>. A nested
 * object in the source is shared by reference with the target, not cloned. The internal
 * original behaved the same way, so this is not a regression — but code that mutates a
 * nested object after conversion will mutate both sides.
 */
public final class BeanConvertUtils {

    private BeanConvertUtils() {
    }

    /**
     * Creates a new {@code targetType} and copies matching properties into it.
     *
     * @return {@code null} if {@code source} is null (matching the original)
     */
    public static <T> T convert(Object source, Class<T> targetType) {
        if (source == null) {
            return null;
        }
        T target = newInstance(targetType);
        BeanUtils.copyProperties(source, target);
        return target;
    }

    /**
     * Converts every element, preserving order.
     *
     * @return {@code null} if {@code sources} is null (matching the original)
     */
    public static <K, T> List<T> convertList(List<K> sources, Class<T> targetType) {
        if (sources == null) {
            return null;
        }
        List<T> result = new ArrayList<>((int) (sources.size() / 0.75d) + 1);
        for (K source : sources) {
            result.add(convert(source, targetType));
        }
        return result;
    }

    private static <T> T newInstance(Class<T> type) {
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "Cannot instantiate " + type.getName()
                            + " — BeanConvertUtils requires a public no-arg constructor", e);
        }
    }
}
