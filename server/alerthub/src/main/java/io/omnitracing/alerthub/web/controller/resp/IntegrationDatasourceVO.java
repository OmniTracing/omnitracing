package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/3/14 14:30
 */
@Data
public class IntegrationDatasourceVO {

    /**
     * id
     */
    private Long id;

    /**
     * 名称
     */
    private String name;

    /**
     * 类型
     */
    private String type;

    /**
     * icon url
     */
    private String icon;

    /**
     * 说明文档
     */
    private String doc;

}
