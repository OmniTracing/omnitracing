package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @create 2024/3/21 19:29
 * @description 通知脚本示例
 */
@Data
public class NotifyScriptTemplate {

    private String type;

    private String typeCode;

    private String scriptContent;

}
