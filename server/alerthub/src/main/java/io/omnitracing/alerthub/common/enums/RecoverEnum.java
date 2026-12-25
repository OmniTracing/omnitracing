package io.omnitracing.alerthub.common.enums;

/**
 * 恢复枚举
 * @create 2024/2/21 16:41
 */
public enum RecoverEnum {

    /**
     * 未恢复
     */
    TRIGGERING("triggering", "未恢复", 0),

    /**
     * 恢复
     */
    RECOVERED("recovered", "恢复", 1),
    ;

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public int getVal() {
        return val;
    }

    /**
     * 状态码
     */
    private final String code;

    /**
     * 描述
     */
    private final String name;

    /**
     * 取值
     */
    private final int val;

    RecoverEnum(String code, String name, int val) {
        this.code = code;
        this.name = name;
        this.val = val;
    }
}
