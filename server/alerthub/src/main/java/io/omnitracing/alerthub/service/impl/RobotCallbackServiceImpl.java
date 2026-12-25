package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.WechatRobotCallbackEvent;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.RobotCallbackService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.common.bo.req.QywxCallBackBO;
import io.omnitracing.alerthub.util.WeWorkVerifyUtils;
import io.omnitracing.alerthub.web.controller.req.RobotCallbackReq;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * @create 2024/1/24 16:19
 * @description 企业微信机器人回调
 */
@Service
@Slf4j
public class RobotCallbackServiceImpl implements RobotCallbackService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private EventBus eventBus;


    @Override
    public void callBackHandle(RobotCallbackReq robotCallbackReq) {
        processCallMsg(robotCallbackReq);
    }

    @Override
    public String callBackVerify(RobotCallbackReq robotCallbackReq) {
        return check(robotCallbackReq.getMsgSignature(),
                robotCallbackReq.getTimestamp(),
                robotCallbackReq.getNonce(),
                robotCallbackReq.getEchoStr());
    }


    private void processCallMsg(RobotCallbackReq robotCallbackReq) {
        try {
            String body = robotCallbackReq.getBody();
            body = WeWorkVerifyUtils.getMsgEncrypt(body);
            String msg = WeWorkVerifyUtils.decrypt(body, apolloApplicationConfig.getRobotCallbackEncodingAESKey(), null);
            QywxCallBackBO callBack = QywxCallBackBO.parseFromInteractionXml(msg);
            log.info("callBack is {}", JSON.toJSONString(callBack));
            //只有按钮事件才处理
            if(!"attachment".equals(callBack.getMsgType())) {
                return;
            }
            QywxCallBackBO.AttachmentItem attachmentItem = callBack.getAttachment();
            QywxCallBackBO.FromUser fromUser = callBack.getFrom();
            WechatRobotCallbackEvent wechatRobotCallbackEvent = new WechatRobotCallbackEvent();
            wechatRobotCallbackEvent.setRobotId(robotCallbackReq.getRobotId());
            if (attachmentItem != null) {
                wechatRobotCallbackEvent.setCallbackId(attachmentItem.getCallbackId());
                QywxCallBackBO.ActionItem actionItem = attachmentItem.getActions();
                if (actionItem != null) {
                    wechatRobotCallbackEvent.setBtnValue(actionItem.getValue());
                    wechatRobotCallbackEvent.setBtnName(actionItem.getName());
                }
            }
            if (fromUser != null) {
                wechatRobotCallbackEvent.setUsername(fromUser.getAlias());
            }
            eventBus.publishEvent(wechatRobotCallbackEvent);
        } catch (Exception e) {
            log.error("processCallMsg handle error:", e);
        }
    }

    public static void main(String[] args) {
        String xmlContent = "<?xml version=\"1.0\" encoding=\"utf-8\"?>\n" +
                "\n" +
                "<xml>\n" +
                "  <From>\n" +
                "    <UserId><![CDATA[demo_user_id]]></UserId>\n" +
                "    <Name><![CDATA[Demo User]]></Name>\n" +
                "    <Alias><![CDATA[demo_user]]></Alias>\n" +
                "  </From>\n" +
                "  <WebhookUrl><![CDATA[https://example.com/webhook/send?key=REPLACE_ME]]></WebhookUrl>\n" +
                "  <ChatId><![CDATA[demo_chat_id]]></ChatId>\n" +
                "  <GetChatInfoUrl><![CDATA[https://example.com/webhook/get_chat_info?code=REPLACE_ME]]></GetChatInfoUrl>\n" +
                "  <MsgId><![CDATA[_jdQESyUQMifMK25gwbVfwAA]]></MsgId>\n" +
                "  <ChatType><![CDATA[single]]></ChatType>\n" +
                "  <MsgType><![CDATA[attachment]]></MsgType>\n" +
                "  <Attachment>\n" +
                "    <CallbackId><![CDATA[button_two_1]]></CallbackId>\n" +
                "    <Actions>\n" +
                "      <Name><![CDATA[btn_processing]]></Name>\n" +
                "      <Value><![CDATA[processing]]></Value>\n" +
                "      <Type><![CDATA[button]]></Type>\n" +
                "    </Actions>\n" +
                "  </Attachment>\n" +
                "  <TriggerId><![CDATA[otIUbUD9SzejhNpm1fzAbgAA]]></TriggerId>\n" +
                "</xml>\n";
        QywxCallBackBO callBack = QywxCallBackBO.parseFromInteractionXml(xmlContent);
        log.info("callBack xml is {}", JSON.toJSONString(callBack));
    }


    private String check(String msgSignature, String timestamp, String nonce, String echoStr) {
        boolean verifyStatus = WeWorkVerifyUtils.verifyCallbackSignature(
                apolloApplicationConfig.getRobotCallbackToken(),
                msgSignature,
                timestamp,
                nonce,
                echoStr);
        AssertUtils.isTrue(verifyStatus, "企业微信回调签名校验失败");
        //解密
        String msg = WeWorkVerifyUtils.decrypt(echoStr, apolloApplicationConfig.getRobotCallbackEncodingAESKey(), null);
        log.info("callBack:{}", msg);
        return msg;
    }

}
