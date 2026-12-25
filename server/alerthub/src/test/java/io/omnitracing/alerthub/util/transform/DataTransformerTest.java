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

import org.junit.Assert;
import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

/**
 * Verifies that the replacement transform engine reproduces the behaviour the existing
 * templates depend on.
 *
 * <p>The fixtures are taken from real rule values in this deployment (see
 * {@code apollo_configs/alerthub.properties}): the smart-dispatch service-name rule and
 * incident-type rule. Those rules are the reason this engine exists, so they are the right
 * thing to assert on — a synthetic "hello ${name}" test would pass even if the
 * {@code $exchange.jsonpath('$')} contract were broken.
 */
public class DataTransformerTest {

    /** Verbatim shape of smart.dispatcher.service.name.rule. */
    private static final String SERVICE_NAME_RULE =
            "#set($elem=$exchange.jsonpath('$'))\n"
                    + "#if($!elem.labels.index_name)\n"
                    + "$!elem.labels.index_name\n"
                    + "#elseif($!elem.labels.service_name)\n"
                    + "$!elem.labels.service_name\n"
                    + "#else\n"
                    + "unknown_service\n"
                    + "#end";

    /** Verbatim shape of smart.dispatcher.incident.type.rule (abridged to 3 branches). */
    private static final String INCIDENT_TYPE_RULE =
            "#set($elem=$exchange.jsonpath('$'))\n"
                    + "#if($!elem.labels.ruleType=='dubbo')dubbo\n"
                    + "#elseif($!elem.labels.ruleType=='http')http\n"
                    + "#else\ndefault\n"
                    + "#end";

    @Test
    public void resolvesNestedLabelFromJson() {
        String json = "{\"labels\":{\"index_name\":\"checkout-api\"}}";
        String out = DataTransformer.evaluate(json, SERVICE_NAME_RULE).trim();
        Assert.assertEquals("checkout-api", out);
    }

    @Test
    public void fallsBackThroughElseIfChain() {
        String json = "{\"labels\":{\"service_name\":\"payment-svc\"}}";
        String out = DataTransformer.evaluate(json, SERVICE_NAME_RULE).trim();
        Assert.assertEquals("payment-svc", out);
    }

    @Test
    public void usesFinalElseWhenNoLabelMatches() {
        String json = "{\"labels\":{}}";
        String out = DataTransformer.evaluate(json, SERVICE_NAME_RULE).trim();
        Assert.assertEquals("unknown_service", out);
    }

    @Test
    public void evaluatesStringEqualityBranch() {
        String json = "{\"labels\":{\"ruleType\":\"http\"}}";
        Assert.assertEquals("http", DataTransformer.evaluate(json, INCIDENT_TYPE_RULE).trim());
    }

    @Test
    public void unknownRuleTypeFallsToDefault() {
        String json = "{\"labels\":{\"ruleType\":\"kafka\"}}";
        Assert.assertEquals("default", DataTransformer.evaluate(json, INCIDENT_TYPE_RULE).trim());
    }

    @Test
    public void exposesAuxiliaryContextWhenProvided() {
        Map<String, Object> vars = new HashMap<>();
        vars.put("suffix", "-prod");
        String out = DataTransformer.evaluate("{}", "$context.suffix", vars);
        Assert.assertEquals("-prod", out.trim());
    }

    @Test
    public void jsonpathRootReturnsNullForMalformedBody() {
        EvaluationContext ctx = new EvaluationContext("not json");
        Assert.assertNull(ctx.jsonpath("$"));
    }

    @Test
    public void jsonpathRootReturnsNullForBlankBody() {
        Assert.assertNull(new EvaluationContext(null).jsonpath("$"));
        Assert.assertNull(new EvaluationContext("").jsonpath("$"));
    }

    @Test
    public void jsonpathRootReturnsNullForJsonArray() {
        // A template that assumes an object must not silently receive a list and then
        // resolve every property to null; returning null keeps the #else branch reachable.
        Assert.assertNull(new EvaluationContext("[1,2,3]").jsonpath("$"));
    }

    @Test(expected = UnsupportedOperationException.class)
    public void nonRootJsonpathFailsLoudly() {
        // Silently returning the root for a sub-path request would produce plausible but
        // wrong values; failing loudly is the deliberate choice.
        new EvaluationContext("{\"a\":1}").jsonpath("$.a");
    }

    @Test(expected = TransformException.class)
    public void nullTemplateIsRejected() {
        DataTransformer.evaluate("{}", null);
    }
}
