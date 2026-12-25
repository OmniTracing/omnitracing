package io.omnitracing.flink.jaeger.trace.processor.utils;

public final class ServiceNodeIdUtil {

    private ServiceNodeIdUtil() {
    }

    public static String generateServiceId(String input) {
        return ShortHashUtil.hash(input == null ? "" : input);
    }
}
