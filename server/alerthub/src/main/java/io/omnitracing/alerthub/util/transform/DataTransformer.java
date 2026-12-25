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

import org.apache.velocity.VelocityContext;
import org.apache.velocity.app.Velocity;
import org.apache.velocity.exception.VelocityException;

import java.io.StringWriter;
import java.util.Map;

/**
 * Evaluates Velocity templates against a JSON payload.
 *
 * <p>Replaces {@code legacy internal DataTransformer}. That class was a
 * thin wrapper around Velocity 2.3 (confirmed at bytecode level) that did three things:
 * create a {@link VelocityContext}, put the payload under {@code exchange} as a
 * {@link EvaluationContext}, and optionally put a variable map under {@code context}. This
 * class does exactly the same, so existing templates keep working unchanged.
 *
 * <p>Why reimplement instead of depending on the original: the original lived in a
 * proprietary module whose exception base class ({@code CeException}) pulled in the whole
 * {@code rosenbridges-core} project. The template language itself is plain Velocity, an
 * Apache project, so there is no need to carry the wrapper.
 *
 * <p>Thread-safety: {@link Velocity#evaluate} is documented as thread-safe for template
 * strings, and each call builds its own context and writer. No shared mutable state.
 */
public final class DataTransformer {

    /** Name of the payload variable in the template context. */
    public static final String PAYLOAD_VAR = "exchange";
    /** Name of the auxiliary variable map in the template context. */
    public static final String CONTEXT_VAR = "context";

    private DataTransformer() {
    }

    /** Evaluates {@code template} against {@code json}. */
    public static String evaluate(String json, String template) throws TransformException {
        return evaluate(json, template, null);
    }

    /**
     * Evaluates {@code template} against {@code json}, exposing {@code variables} as
     * {@code $context} when non-null.
     *
     * @param json      JSON payload; may be null (then {@code $exchange} resolves to null)
     * @param template  Velocity template
     * @param variables extra variables, or null
     * @return the rendered result
     */
    public static String evaluate(String json, String template,
                                  Map<String, Object> variables) throws TransformException {
        if (template == null) {
            throw new TransformException("Transform template must not be null");
        }

        VelocityContext ctx = new VelocityContext();
        ctx.put(PAYLOAD_VAR, new EvaluationContext(json));
        if (variables != null) {
            ctx.put(CONTEXT_VAR, variables);
        }

        StringWriter writer = new StringWriter();
        try {
            // "transform" is the template name used in error messages; Velocity needs a name
            // to attribute parse errors, and a stable one makes the failures greppable.
            boolean ok = Velocity.evaluate(ctx, writer, "transform", template);
            if (!ok) {
                throw new TransformException("Transform template produced no output");
            }
            return writer.toString();
        } catch (VelocityException e) {
            throw new TransformException("Transform failed: " + e.getMessage(), e);
        }
    }
}
