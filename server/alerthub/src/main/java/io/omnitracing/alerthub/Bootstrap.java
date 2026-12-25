package io.omnitracing.alerthub;

import lombok.extern.slf4j.Slf4j;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Application entry point.
 *
 * <p>{@code @EnableApolloConfig} was removed: configuration now comes from Spring Boot's
 * standard property sources (mounted ConfigMap/Secret files, environment, or
 * {@code --key=value} overrides). See docs/adr/0001-replace-apollo-with-k8s-configmap-and-secret.md.
 *
 * <p>{@code @EnableScheduling} was added because the scheduled jobs previously relied on an
 * external xxl-job executor to fire them (via the {@code @XxlJob} annotation). With that
 * executor gone, the jobs are driven in-process by {@code @Scheduled}.
 *
 * <p>Note on the Apollo change: the properties previously served by Apollo included
 * {@code @Value} keys with defaults, so a deployment that does not supply them still starts —
 * but with default values, which for things like rule templates means features look
 * configured while doing nothing useful. Supply the keys listed in
 * {@code apollo_configs/alerthub.properties} through the ConfigMap.
 */
@EnableAsync
@EnableScheduling
@SpringBootApplication
@MapperScan("io.omnitracing.alerthub.repository")
@Slf4j
public class Bootstrap {

    public static void main(String[] args) {
        SpringApplication.run(Bootstrap.class, args);
    }

}
