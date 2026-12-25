package io.omnitracing.alerthub.common.bo.resp;

import io.omnitracing.alerthub.common.enums.AlertSendResultEnum;
import lombok.Data;
import lombok.NoArgsConstructor;



/**
 * @create 2023/12/22 10:43
 * @description 告警通知返回对象
 */
@Data
@NoArgsConstructor
public class AlertNotifyRespBO {

    /**
     * 发送通知状态
     */
    private AlertSendResultEnum sendResult;

    /**
     * 告警渠道
     */
    private Integer alertChannel;

    /**
     * 通知失败的详情内容
     */
    private AlertNotifyErrorRespBO errorRespBO = new AlertNotifyErrorRespBO();

    /**
     * 扩展对象
     */
    private String ext;


    public static AlertNotifyRespBO success() {
        return new AlertNotifyRespBO(AlertSendResultEnum.SUCCESS);
    }

    //发送通道被关闭专用
    public static AlertNotifyRespBO close() {
        return new AlertNotifyRespBO(AlertSendResultEnum.CLOSE);
    }

    public static AlertNotifyRespBO fail(AlertNotifyErrorRespBO alertNotifyErrorRespBO) {
        return new AlertNotifyRespBO(AlertSendResultEnum.FAIL,alertNotifyErrorRespBO);
    }

    public boolean isSuccess() {
        return AlertSendResultEnum.SUCCESS.equals(this.getSendResult());
    }

    public AlertNotifyRespBO(AlertSendResultEnum sendResult) {
        this.sendResult = sendResult;
    }

    public AlertNotifyRespBO(AlertSendResultEnum sendResult, AlertNotifyErrorRespBO errorRespBO) {
        this.sendResult = sendResult;
        this.errorRespBO = errorRespBO;
    }
}
