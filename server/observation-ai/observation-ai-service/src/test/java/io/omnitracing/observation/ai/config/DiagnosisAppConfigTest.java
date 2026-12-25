package io.omnitracing.observation.ai.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import java.beans.IntrospectionException;
import java.beans.Introspector;
import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class DiagnosisAppConfigTest {

    @Test
    void removedAdmissionConfigurationIsNotExposed() throws IntrospectionException {
        Set<String> propertyNames = Arrays.stream(
                        Introspector.getBeanInfo(DiagnosisAppConfig.class).getPropertyDescriptors())
                .map(descriptor -> descriptor.getName())
                .collect(Collectors.toSet());

        assertFalse(propertyNames.contains(String.join("", "admission", "DefaultPolicy")));
    }

    /**
     * 原用例断言默认值必须等于某个内部域名（为防 http→https 302 导致 POST 体丢失）。
     * 开源版不再内置任何默认端点，因此改为守护同一意图的两条规则：
     *   1) 不得内置默认地址（必须由部署方显式配置）；
     *   2) 若将来再加默认值，必须是 https。
     */
    @Test
    void workflowEndpointHasNoBuiltInDefaultAndNeverDefaultsToPlainHttp() throws NoSuchFieldException {
        Field endpoint = DiagnosisAppConfig.class.getDeclaredField("workflowEndpoint");
        Value value = endpoint.getAnnotation(Value.class);
        String expr = value.value();

        assertEquals("${diagnosis.workflow.endpoint:}", expr);
        assertFalse(expr.contains(":http://"), "workflow 端点默认值不得为明文 http（会被 302 到 https 并丢失 POST 体）");
    }

    @Test
    void agentEndpointIsBoundFromConfigAndHasNoBuiltInHost() throws NoSuchFieldException {
        Field endpoint = DiagnosisAppConfig.class.getDeclaredField("agentEndpoint");
        Value value = endpoint.getAnnotation(Value.class);
        assertEquals("${diagnosis.agent.endpoint:}", value.value());
        assertFalse(value.value().contains(":http://"), "agent endpoint must not default to plain http");
    }

    @Test
    void workflowKafkaAndRetrySettingsAreNotExposed() throws IntrospectionException {
        Set<String> propertyNames = Arrays.stream(
                        Introspector.getBeanInfo(DiagnosisAppConfig.class).getPropertyDescriptors())
                .map(descriptor -> descriptor.getName())
                .collect(Collectors.toSet());

        assertFalse(propertyNames.contains(String.join("", "workflow", "KafkaTopic")));
        assertFalse(propertyNames.contains(String.join("", "workflow", "KafkaDltTopic")));
        assertFalse(propertyNames.contains(String.join("", "workflow", "RetryIntervalMillis")));
        assertFalse(propertyNames.contains(String.join("", "workflow", "RetryMaxAttempts")));
    }
}
