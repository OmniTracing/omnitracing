package io.omnitracing.observation.ai.vo.req;

import lombok.Data;

/**
 * 创建会话请求
 *
 * @date 2026/7/6
 */
@Data
public class CreateRelationRequestVO {

    /** 创建人 */
    private String createdBy;

    /** 会话标题 */
    private String title;
}
