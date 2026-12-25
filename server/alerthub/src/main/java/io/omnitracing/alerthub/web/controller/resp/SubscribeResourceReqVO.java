package io.omnitracing.alerthub.web.controller.resp;


import lombok.Data;

/**
 * @create 2024/4/9 11:06
 * @description 资源订阅请求VO
 */
@Data
public class SubscribeResourceReqVO {

    private Long id;

    /**
     * 资源名称（搜索关键字）
     */
    private String resourceName;

    /**
     * 资源名称枚举类型（下拉框内容）
     */
    private String resourceNameLabel;

    /**
     * 资源类型
     *
     * @see io.omnitracing.alerthub.common.enums.ResourceTypeEnum
     */
    private String resourceType;

    private Long userId;

    private int pageNo;

    private int pageSize = 10;
}
