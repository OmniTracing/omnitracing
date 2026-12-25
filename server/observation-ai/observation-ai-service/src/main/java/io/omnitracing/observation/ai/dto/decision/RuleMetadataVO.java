package io.omnitracing.observation.ai.dto.decision;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 触发规则元数据视图(供前端表单渲染与字段校验)。
 *
 * @since M2.0 (Story diagnosis-trigger-rule-management Phase 4)
 */
@Data
public class RuleMetadataVO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 支持的字段定义列表 */
    private List<FieldDef> fields;

    /** 动作选项列表 */
    private List<Option> actions;

    /** 逻辑算子列表(AND/OR) */
    private List<String> logicOperators;

    /** 默认每页条数 */
    private Integer pageSizeDefault;

    /** 最大每页条数 */
    private Integer pageSizeMax;

    /**
     * 字段定义。
     */
    @Data
    public static class FieldDef implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 字段名 */
        private String key;

        /** 中文标签 */
        private String label;

        /** 值类型(STRING/ENUM/NUMBER) */
        private String valueType;

        /** 支持的算子列表 */
        private List<String> operators;

        /** 最小值数量 */
        private Integer minValues;

        /** 是否允许多值 */
        private Boolean multiple;

        /** 是否自定义键(labels.* 模式) */
        private Boolean customKey;
    }

    /**
     * 选项(通用键值对)。
     */
    @Data
    public static class Option implements Serializable {

        private static final long serialVersionUID = 1L;

        /** 选项值 */
        private String value;

        /** 选项标签 */
        private String label;
    }
}
