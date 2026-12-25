package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @date 2026/2/27
 * @description 告警模版配置
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AlertTemplateVisualizationRespVO {

    /**
     * 模版前置变量配置
     */
    private List<AlertTemplatePropertiesItem> variables;

    /**
     * 可下拉的颜色配置选项
     */
    private List<SelectionItemVO> colors;

    /**
     * 模版配置内置变量列表
     */
    private List<SelectionItemVO> innerVariables;

    //告警配置变量详情
    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class AlertTemplatePropertiesItem {

        /**
         * 模版key
         */
        private String key;

        /**
         * 编辑框下拉选项
         */
        private SelectionItemVO selectionItemVO;

        /**
         * 默认颜色
         */
        private String color;

    }

}
