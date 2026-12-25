package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.fastjson.annotation.JSONField;
import com.google.common.collect.Maps;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.util.AssertUtils;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.apache.commons.collections4.CollectionUtils;

import java.util.*;


/**
 * @create 2024/1/22 19:55
 * @description 企业微信机器人通知请求BO
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class WeWorkRobotNotifyReqBO {

    private String webHookUrl;

    /**
     * 企业微信名称，一次推送最多100个,多个用｜符号划分
     */
    @JSONField(name = "chatid")
    private String chatId;

    /**
     * 消息格式
     */
    @JSONField(name = "msgtype")
    private String msgType;

    /**
     * 文案内容填充在这里面
     */
    @JSONField(name = "markdown")
    private Map<String, Object> markdown;

    /**
     * 故障严重等级
     */
    private String severity;

    public static WeWorkRobotNotifyReqBO buildNotifyReqBO(List<String> usernameList, String content, List<RobotNotifyBtnReqBO> robotNotifyBtnReqBOS,String severity) {
        AssertUtils.isNotEmpty(usernameList, "用户名不能为空");
        StringJoiner stringJoiner = new StringJoiner("|");
        for (String username : usernameList) {
            stringJoiner.add(username);
        }
        Map<String, Object> markdown = Maps.newHashMapWithExpectedSize(1);
        markdown.put(AlertDispatcherConstants.CONTENT_PROP, content);
        WeWorkRobotNotifyReqBO reqBO = new WeWorkRobotNotifyReqBO();
        reqBO.setMsgType(AlertDispatcherConstants.MARKDOWN_PROP);
        if (CollectionUtils.isNotEmpty(robotNotifyBtnReqBOS)) {
            markdown.put(AlertDispatcherConstants.ATTACHMENTS_PROP, robotNotifyBtnReqBOS);
        }
        reqBO.setSeverity(severity);
        reqBO.setChatId(stringJoiner.toString());
        reqBO.setMarkdown(markdown);
        return reqBO;
    }

    public static WeWorkRobotNotifyReqBO buildBroadcastReqBO(String content, String webHookUrl, List<RobotNotifyBtnReqBO> robotNotifyBtnReqBOS) {
        Map<String, Object> markdown = Maps.newHashMapWithExpectedSize(1);
        markdown.put(AlertDispatcherConstants.CONTENT_PROP, content);
        WeWorkRobotNotifyReqBO reqBO = new WeWorkRobotNotifyReqBO();
        reqBO.setWebHookUrl(webHookUrl);
        reqBO.setMsgType(AlertDispatcherConstants.MARKDOWN_PROP);
        if (CollectionUtils.isNotEmpty(robotNotifyBtnReqBOS)) {
            markdown.put(AlertDispatcherConstants.ATTACHMENTS_PROP, robotNotifyBtnReqBOS);
        }
        reqBO.setMarkdown(markdown);
        return reqBO;
    }
}
