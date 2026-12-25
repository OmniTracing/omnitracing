package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.service.RobotCallbackService;
import io.omnitracing.alerthub.web.controller.req.RobotCallbackReq;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;


/**
 * @create 2024/1/24 16:17
 * @description 企业微信机器人回调控制器
 */
@RestController
@RequestMapping("/robot")
@Slf4j
public class RobotCallbackController {

    @Autowired
    private RobotCallbackService robotCallBackService;

    /**
     * 企业微信回调
     * 参数 必须 说明
     * msg_signature 是 企业微信加密签名，msg_signature结合了开发者填写的token、请求中的timestamp、nonce参数、加密的消息体
     * timestamp 是 时间戳
     * nonce 是 随机数，两个小时内保证不重复
     * echostr 是 加密的字符串。需要解密得到消息内容明文，解密后有random、msg_len、msg三个字段，其中msg即为消息内容明文
     */
    @RequestMapping(value = "callback", method = RequestMethod.GET)
    public String urlVerify(@RequestParam(value = "msg_signature") String msgSignature,
                          @RequestParam(value = "timestamp") String timestamp,
                          @RequestParam(value = "nonce") String nonce,
                          @RequestParam(value = "echostr") String echostr) {

        log.info("企业微信机器人----url验证 原始参数: msg_signature={},timestamp={},nonce={},echostr={}",
                msgSignature, timestamp, nonce, echostr);
        RobotCallbackReq robotCallbackReq = new RobotCallbackReq();
        robotCallbackReq.setEchoStr(echostr);
        robotCallbackReq.setTimestamp(timestamp);
        robotCallbackReq.setMsgSignature(msgSignature);
        robotCallbackReq.setNonce(nonce);
        //校验，并返回结果
        return robotCallBackService.callBackVerify(robotCallbackReq);
    }


    /**
     * 企业微信回调
     * 参数 必须 说明
     * msg_signature 是 企业微信加密签名，msg_signature结合了开发者填写的token、请求中的timestamp、nonce参数、加密的消息体
     * timestamp 是 时间戳
     * nonce 是 随机数，两个小时内保证不重复
     * body 是 加密的字符串。需要解密得到消息内容明文，解密后有random、msg_len、msg三个字段，其中msg即为消息内容明文
     */
    @RequestMapping(value = "callback", method = RequestMethod.POST)
    public void callback(@RequestParam(value = "msg_signature") String msgSignature,
                         @RequestParam(value = "timestamp") String timestamp,
                         @RequestParam(value = "nonce") String nonce,
                         @RequestParam(value = "robotId",required = false) String robotId,
                         @RequestBody String body) {

        log.info("企业微信机器人---回调 原始参数: msg_signature={},timestamp={},nonce={},body={},robotId={}",
                msgSignature, timestamp, nonce, body, robotId);
        //消息解析处理
        RobotCallbackReq robotCallbackReq = new RobotCallbackReq();
        robotCallbackReq.setBody(body);
        robotCallbackReq.setTimestamp(timestamp);
        robotCallbackReq.setMsgSignature(msgSignature);
        robotCallbackReq.setNonce(nonce);
        robotCallbackReq.setRobotId(robotId);
        robotCallBackService.callBackHandle(robotCallbackReq);
    }
}
