package io.omnitracing.observation.datacollector.web.config;

import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

/**
 * 采集器通用配置
 */
@Configuration
@Slf4j
@Data
public class CollectorConfig {

    /**
     * 环境信息
     */
    @Value("${metric.service.namespace:}")
    private String namespace;

    @Value("${internet.proxy.modid:0}")
    private Integer modid;

    @Value("${internet.proxy.cmdid:0}")
    private Integer cmdid;

    @Value("${internal.tencentcloudapi.enable:false}")
    private boolean enableInternal;

    @Value("${tencent.cloud.pull.enabled:false}")
    private boolean cloudPullEnabled;

    @Value("${paas.instance.default.region:}")
    private String defaultRegion;

    @Value("${tencent.cloud.api.secret.id:}")
    private String tencentCloudApiSecretId;

    @Value("${tencent.cloud.api.secret.key:}")
    private String tencentCloudApiSecretKey;

    @Value("${db.brain.name:dbbrain}")
    private String dbBrainName;

    @Value("${inner.tencent.cloud.api.address:}")
    private String innerTencentCloudApiAddress;
}
