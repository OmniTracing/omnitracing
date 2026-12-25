package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/2/20 17:49
 * @description 智能分派结果
 */
@Data
public class SmartDispatcherRespBO {

    /**
     * 通知人名称
     */
    private List<Long> userIds;

    /**
     * 通知模版id
     */
    private Long templateId;

}
