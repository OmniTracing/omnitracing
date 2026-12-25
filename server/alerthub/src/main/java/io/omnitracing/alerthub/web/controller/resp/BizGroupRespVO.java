package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @create 2024/4/7 20:03
 * @description
 */
@AllArgsConstructor
@Data
public class BizGroupRespVO {

    private Long groupId;

    private String groupName;
}
