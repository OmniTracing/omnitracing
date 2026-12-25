package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

/**
 * @create 2024/1/3 11:23
 * @description
 */
@Data
public class AlertDispatcherRuleItemVO {

    private String key;

    /**
     * ==,!=
     */
    private String operate;

    private String[] value;
}
