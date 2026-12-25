package io.omnitracing.alerthub;

public enum DatasourceEnum {

    /**
     * n9e
     */
    N9E("n9e", "N9E"),

    /**
     * grafana
     */
    GRAFANA("grafana", "Grafana"),

    /**
     * 研发部cms
     */
    TME_CMS("tme_cms", "TmeCms"),

    /**
     * prometheus
     */
    PROMETHEUS("prometheus", "Prometheus"),

    /**
     * 腾讯云监控
     */
    TENCENT_CLOUD_CMS("tencent_cms", "腾讯云监控"),

    /**
     * ZABBIX
     */
    ZABBIX("ZABBIX", "ZABBIX"),

    /**
     * 错误日志
     */
    ERROR_LOG("ERROR_LOG", "错误日志"),

    /**
     * 错误日志
     */
    CUSTOM("custom", "自定义"),
    ;

    private String code;
    private String name;

    DatasourceEnum(String code, String name) {
        this.code = code;
        this.name = name;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }
}
