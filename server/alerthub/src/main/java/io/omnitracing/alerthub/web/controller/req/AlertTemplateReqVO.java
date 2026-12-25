package io.omnitracing.alerthub.web.controller.req;

import io.omnitracing.alerthub.common.enums.AlertTemplateStatusEnum;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateEditReqVO;
import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/3/18 17:20
 * @description
 */
@Data
public class AlertTemplateReqVO {

    /**
     * 模版id
     */
    private Long id;

    /**
     * 异常类型
     * @see  io.omnitracing.alerthub.common.enums.AlertErrorTypeEnum
     */
    private Integer errorType;

    /**
     * 查询类型，我创建的/所有的
     * @see io.omnitracing.alerthub.common.enums.AlertTemplateQueryTypeEnum
     */
    private String queryType;

    /**
     * 模版名称
     */
    private String templateName;

    /**
     * 转换内容
     */
    private String transformVal;

    /**
     * 转换规则
     */
    private String transformRule;

    /**
     * 备注
     */
    private String remark;

    /**
     * 通知渠道
     * @see AlertChannelEnum
     */
    private Integer alertChannel;

    /**
     * 模版状态
     * @see AlertTemplateStatusEnum
     */
    private Integer status;

    /**
     * 编辑模版类型
     * @see io.omnitracing.alerthub.common.enums.AlertTemplateEditTypeEnum
     */
    private Integer editType;

    /**
     * 使用模版的业务组id集合
     */
    private List<Long> bizGroupIdList;

    private Integer pageNo;

    private Integer pageSize;

    private List<Map<String,String>> variables;

    /**
     * 可视化编辑请求VO
     */
    private AlertTemplateEditReqVO visualizationReq;

    /**
     * 项目组id
     */
    private Integer projectId;

}
