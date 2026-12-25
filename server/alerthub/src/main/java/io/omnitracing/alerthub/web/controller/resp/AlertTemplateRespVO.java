package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.common.enums.AlertTemplateStatusEnum;
import lombok.Data;

import java.util.List;

/**
 * @create 2024/3/18 17:09
 * @description 模版内容
 */
@Data
public class AlertTemplateRespVO {

    /**
     * 模版id
     */
    private Long id;

    /**
     * 组别id
     */
    private String groupName;

    /**
     * 模版名称
     */
    private String templateName;

    /**
     * 转换脚本内容
     */
    private String transformRule;

    /**
     * 备注
     */
    private String remark;

    /**
     * 使用次数
     */
    private String useCount;

    /**
     * 模版状态
     * @see AlertTemplateStatusEnum
     */
    private Integer status;

    /**
     * 模版编辑类型
     * @see io.omnitracing.alerthub.common.enums.AlertTemplateEditTypeEnum
     */
    private Integer editType;

    /**
     * 正在使用该模版的业务组信息
     */
    private List<AlertTemplateGroupRespVO> inUseBusiGroupList;

    /**
     * 可以使用改模版的业务组信息
     */
    private List<AlertTemplateGroupRespVO> canUseBusiGroupList;

    /**
     * 通知脚本内容
      */
    private List<NotifyScriptTemplate> notifyScriptTemplates;

    /**
     * 告警模版编辑结构
     */
    private AlertTemplateVisualizationRespVO alertTemplateVisualizationRespVO;

    /**
     * 创建人
     */
    private String createBy;

    private String updateAt;

    private String updateBy;

    /**
     * 适合使用的项目id集合
     */
    private List<Integer> projectIdList;
}
