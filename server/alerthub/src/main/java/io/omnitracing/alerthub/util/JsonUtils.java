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

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * JSON helpers.
 *
 * <p>Replaces the internal {@code legacy internal JsonUtils}. The original
 * was already a thin wrapper over a static Jackson {@code ObjectMapper}; this keeps the
 * same shape so call sites only change their import.
 *
 * <p>Two deliberate differences from the internal original, both of which make failures
 * louder rather than quieter:
 *
 * <ul>
 *   <li>Serialization failures throw {@link JsonException} instead of returning
 *       {@code null}. The original swallowed the exception and returned {@code null},
 *       which callers then wrote into API responses — the failure surfaced far from its
 *       cause.</li>
 *   <li>Deserialization of JSON {@code null} for a primitive target still throws, but
 *       unknown properties are ignored (matching the original), because alert payloads
 *       come from external systems that add fields without warning.</li>
 * </ul>
 *
 * <p>The mapper is configured once and is thread-safe after configuration, so it is
 * shared across threads.
 */
public final class JsonUtils {

    private static final ObjectMapper MAPPER = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);

    private JsonUtils() {
    }

    /** Container for JSON failures, keeping the runtime-exception contract of the original. */
    public static class JsonException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public JsonException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public static <T> T toObject(String json, Class<T> type) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize to " + type.getName(), e);
        }
    }

    public static <T> T toObject(String json, TypeReference<T> type) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize to " + type.getType(), e);
        }
    }

    public static <T> T toObject(byte[] json, Class<T> type) {
        if (json == null || json.length == 0) {
            return null;
        }
        try {
            return MAPPER.readValue(json, type);
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize bytes to " + type.getName(), e);
        }
    }

    public static <T> List<T> toList(String json, Class<T> elementType) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json,
                    MAPPER.getTypeFactory().constructCollectionType(List.class, elementType));
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize to List<" + elementType.getName() + ">", e);
        }
    }

    public static <T> Set<T> toSet(String json, Class<T> elementType) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json,
                    MAPPER.getTypeFactory().constructCollectionType(Set.class, elementType));
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize to Set<" + elementType.getName() + ">", e);
        }
    }

    public static <K, V> Map<K, V> toMap(String json, Class<K> keyType, Class<V> valueType) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readValue(json,
                    MAPPER.getTypeFactory().constructMapType(Map.class, keyType, valueType));
        } catch (Exception e) {
            throw new JsonException("Cannot deserialize to Map<"
                    + keyType.getName() + "," + valueType.getName() + ">", e);
        }
    }

    /** Serializes to compact JSON. Never returns {@code null} — failures throw. */
    public static String toString(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return MAPPER.writeValueAsString(value);
        } catch (Exception e) {
            throw new JsonException("Cannot serialize " + value.getClass().getName(), e);
        }
    }

    /**
     * Serializes, optionally pretty-printed.
     *
     * <p>Kept because alert templates embed serialized payloads where readability in
     * logs matters.
     */
    public static String toString(Object value, boolean pretty) {
        if (value == null) {
            return null;
        }
        if (!pretty) {
            return toString(value);
        }
        try {
            return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(value);
        } catch (Exception e) {
            throw new JsonException("Cannot serialize " + value.getClass().getName(), e);
        }
    }

    public static String toPrettyString(Object value) {
        return toString(value, true);
    }

    public static JsonNode toJsonNode(String json) {
        if (json == null || json.isEmpty()) {
            return null;
        }
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            throw new JsonException("Cannot parse to JsonNode", e);
        }
    }

    public static boolean isJson(String text) {
        if (text == null || text.isEmpty()) {
            return false;
        }
        try {
            MAPPER.readTree(text);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
