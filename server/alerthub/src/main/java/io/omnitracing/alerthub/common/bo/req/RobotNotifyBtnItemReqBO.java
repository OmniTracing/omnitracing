package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

/**
 * @create 2024/1/23 11:44
 * @description
 */
@Data
public class RobotNotifyBtnItemReqBO {

    //按钮的名称，不会展示在前端
    private String name;
    //按钮文案
    private String text;
    private String type;
    //按钮的值
    private String value;
    @JSONField(name = "replace_text")
    private String replaceText;
    @JSONField(name = "border_color")
    private String borderColor;
    @JSONField(name = "text_color")
    private String textColor;
}
