package io.omnitracing.flink.jaeger.trace.processor.utils;

import org.apache.flink.api.java.utils.ParameterTool;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;

public final class PropConfigUtil {

    private PropConfigUtil() {
    }

    public static ParameterTool createParameterTool(String[] args) throws IOException {
        ParameterTool cli = ParameterTool.fromArgs(args != null ? args : new String[0]);
        Properties props = new Properties();
        try (InputStream in = PropConfigUtil.class.getClassLoader().getResourceAsStream("application.properties")) {
            if (in != null) {
                props.load(in);
            }
        }
        Map<String, String> merged = new HashMap<>();
        for (String name : props.stringPropertyNames()) {
            merged.put(name, props.getProperty(name));
        }
        ParameterTool base = ParameterTool.fromMap(merged);
        return base.mergeWith(ParameterTool.fromSystemProperties()).mergeWith(cli);
    }
}
