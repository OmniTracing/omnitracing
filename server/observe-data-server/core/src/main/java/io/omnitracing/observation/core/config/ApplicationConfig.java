package io.omnitracing.observation.core.config;

import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @create 2025/10/17 15:42
 * @description TODO
 */
@Configuration
@Data
public class ApplicationConfig {
    @Value("${prometheus.host:http://victoria-metrics:8428}")
    private String prometheusHost;

    @Value("#{'${metric.system.name.pre:http,jvm,process,system}'.split(',')}")
    private List<String> metricSystemNamePre;

    @Value("#{'${metric.system.label.name:service_name,service_namespace,instance}'.split(',')}")
    private List<String> metricSystemLabelName;

}
