package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.common.bo.req.WeWorkApplicationNotifyReqBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyErrorRespBO;
import io.omnitracing.alerthub.common.bo.resp.AlertNotifyRespBO;
import io.omnitracing.alerthub.common.enums.AlertChannelEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.WeWorkApplicationNotifyService;
import io.omnitracing.alerthub.notify.plugin.WebhookChannelPlugin;
import io.omnitracing.alerthub.notify.spi.NotificationChannelPlugin;
import io.omnitracing.alerthub.util.DateUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.UUID;

/**
 * @create 2024/10/11 16:43
 * @description 企业微信应用通知service
 */
@Service
public class WeWorkApplicationNotifyServiceImpl implements WeWorkApplicationNotifyService {

    @Autowired
    private WebhookChannelPlugin webhookChannel;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public AlertNotifyRespBO sendMsg(WeWorkApplicationNotifyReqBO weWorkApplicationNotifyReqBO) {
        // Was MopsServiceFacade#sendMessage, an internal MOPS gateway. WeCom application
        // messages are now delivered through the generic webhook channel (ADR-0004): point
        // omnitracing.notify.webhook.url at the WeCom app endpoint and this path works
        // without an internal service.
        NotificationChannelPlugin.Result result = webhookChannel.send(
                new NotificationChannelPlugin.Message(
                        new ArrayList<>(weWorkApplicationNotifyReqBO.getToUsers()),
                        null,
                        weWorkApplicationNotifyReqBO.getContent(),
                        apolloApplicationConfig.getWeWorkApplicationNotifyTemplateId(),
                        String.valueOf(DateUtil.getCurrentDate().getTime()),
                        UUID.randomUUID().toString(),
                        Collections.emptyMap()));
        if (result.isSuccess()) {
            return AlertNotifyRespBO.success();
        }
        AlertNotifyErrorRespBO errorRespBO = new AlertNotifyErrorRespBO();
        errorRespBO.setFailReceivers(weWorkApplicationNotifyReqBO.getToUsers());
        errorRespBO.setAlertChannel(AlertChannelEnum.SINGLE_WECHAT_APPLICATION.getCode());
        // The internal gateway's numeric code no longer exists; surface whether the channel
        // was merely unconfigured or actually failed.
        errorRespBO.setAlertErrorCode(result.isSkipped() ? "NOT_CONFIGURED" : "SEND_FAILED");
        return AlertNotifyRespBO.fail(errorRespBO);
    }

}
