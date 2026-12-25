package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @date 2026/2/27
 * @description 告警模版编辑请求VO
 */
@Data
public class AlertTemplateEditReqVO {

    private List<EditItemReqVO> editItemReqVOList;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EditItemReqVO {

        private String labelKey;

        private String labelValue;

        private String color;
    }
}
