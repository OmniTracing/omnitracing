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
package io.omnitracing.alerthub.util.transform;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.Map;

/**
 * Exposes a JSON body to a Velocity template as {@code $exchange}.
 *
 * <p>Templates in this project (field-routing rules for smart dispatch, alert templates,
 * label conversion) are written against a context variable named {@code exchange} and call
 * {@code $exchange.jsonpath('...')} to reach into the payload, for example:
 *
 * <pre>{@code
 * #set($elem=$exchange.jsonpath('$'))
 * #if($!elem.labels.index_name)$!elem.labels.index_name#else unknown_service#end
 * }</pre>
 *
 * <p>This class reproduces that contract: {@code jsonpath("$")} returns the parsed root
 * object as a map, so {@code $elem.labels.index_name} resolves through Velocity's normal
 * property traversal. Returning a {@link Map} (not a {@link JsonNode}) is deliberate — the
 * templates index into plain structures, and Jackson's node API would not expose them the
 * same way.
 *
 * <p>Only the root path is supported. That is the only form the templates use; adding
 * general JSONPath support would mean depending on a JSONPath library and reimplementing
 * semantics nobody has exercised.
 */
public class EvaluationContext {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final String body;

    public EvaluationContext(String body) {
        this.body = body;
    }

    public String getBody() {
        return body;
    }

    /**
     * Resolves a JSONPath expression against the body.
     *
     * @param path currently only {@code "$"} (the root) is meaningful
     * @return the root as a {@code Map} when the body is a JSON object, or {@code null} when
     *         the body is blank, malformed, or not an object
     */
    public Object jsonpath(String path) {
        if (body == null || body.isEmpty()) {
            return null;
        }
        if (path != null && !"$".equals(path.trim())) {
            // Fail loudly rather than silently returning the root: a template asking for a
            // sub-path would otherwise get the whole document and produce plausible-looking
            // but wrong values.
            throw new UnsupportedOperationException(
                    "Only the root JSONPath \"$\" is supported, got: " + path);
        }
        try {
            JsonNode node = MAPPER.readTree(body);
            if (node == null || !node.isObject()) {
                return null;
            }
            return MAPPER.convertValue(node, Map.class);
        } catch (Exception e) {
            return null;
        }
    }
}
