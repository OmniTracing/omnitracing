package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * @create 2024/3/21 17:46
 * @description 告警模版关联的业务组响应VO
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class AlertTemplateGroupRespVO {

    private Long groupId;

    private String groupName;
}
