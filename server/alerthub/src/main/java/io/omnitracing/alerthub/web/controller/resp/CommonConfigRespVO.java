package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/4/3 14:59
 * @description
 */
@Data
public class CommonConfigRespVO {

    /**
     * 模版说明文档内容（markDown格式）
     */
    private String templateDosContent;

    /**
     * 通知模版脚本例子
     */
    private String notifyExampleTemplate;

    /**
     * 通知模版脚本List
     */
    private List<NotifyScriptTemplate> notifyScriptTemplates;

    /**
     * 用户所在的业务组
     */
    private List<BizGroupRespVO> myBusiGroupNamelist;
}
