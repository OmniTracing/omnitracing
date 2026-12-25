package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;


/**
 * @create 2024/11/20 19:26
 * @description 电话通知请求BO
 */
@Data
public class PhoneCallReqBO {

    /**
     * 语音读取中的标题部分（建议控制在10个字符左右）
     */
    private String title;

    /**
     * 语音读取中的内容部分
     */
    @JSONField(name = "read_msg")
    private String readMsg;

    /**
     * 内容文案（会在应用提醒模块展示）
     */
    @JSONField(name = "content_msg")
    private String contentMsg;

    /**
     * 接收人，示例：name1;name2
     * 通知会有先后顺序，如果name1收不到则传递给name2
     */
    private String receiver;

}
