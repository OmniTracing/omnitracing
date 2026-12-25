package io.omnitracing.alerthub.common.bo.req;

import com.alibaba.fastjson.JSONObject;

import java.util.Map;

import io.omnitracing.alerthub.util.WeWorkVerifyUtils;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.experimental.Accessors;
import org.apache.commons.lang3.StringUtils;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * 企业微信消息实体
 */
@Accessors(chain = true)
@Getter
@Setter
@ToString(callSuper = true)
public class QywxCallBackBO {

    private static final String MSGTYPE = "msgtype";
    private static final String MSG_TYPE = "MsgType";
    private static final String MSG_ID = "MsgId";
    private static final String CALLBACK_ID = "CallbackId";
    private static final String RESPONSE_URL = "response_url";
    private static final String GET_CHAT_INFO_URL = "get_chat_info_url";
    private static final String CHATID = "chatid";
    private static final String CHAT_ID = "ChatId";
    private static final String CHAT_TYPE = "ChatType";

    private static final String INTERACTION = "interaction";
    private static final String REPORT_DATA = "report_data";
    private static final String INPUT_JSON = "input_json";
    private static final String INPUT_TEXT = "input_text";

    private static final String FROM = "from";
    private static final String NAME = "name";
    private static final String USERID = "userid";
    private static final String ALIAS = "alias";

    private static final String CAPITAL_FROM = "From";
    private static final String CAPITAL_NAME = "Name";
    private static final String CAPITAL_USERID = "UserId";
    private static final String CAPITAL_ALIAS = "Alias";

    private static final String TEXT = "Text";
    private static final String CONTENT = "Content";

    private static final String ATTACHMENT = "Attachment";
    private static final String ACTIONS = "Actions";
    private static final String ACTION_VALUE = "Value";
    private static final String ACTION_TYPE = "Type";
    private static final String ACTION_NAME= "Name";

    /**
     * 消息类型
     */
    private String msgType;

    /**
     * 响应url
     */
    private String responseUrl;

    /**
     * 来源
     */
    private FromUser from;

    /**
     * 点击的按钮内容
     */
    private AttachmentItem attachment;

    /**
     * 输入文本
     */
    private String text;

    /**
     * 获取会话id
     */
    private String getChatInfoUrl;

    /**
     * chatId
     */
    private String chatId;

    /**
     * msgId
     */
    private String msgId;

    /**
     * 会话类型: single, group, blackboard和blackboard_reply分别表示单聊，群聊，小黑板帖子和小黑板帖子回复
     */
    private String chatType;


    private Interaction interaction;

    /**
     * 从xml中解析出回调对象
     *
     * @param xml
     * @return
     */
    public static QywxCallBackBO parseFromInteractionXml(String xml) {
        QywxCallBackBO callback = new QywxCallBackBO();
        Element root = WeWorkVerifyUtils.extractRoot(xml);
        String msgType = parseText(root, MSGTYPE);
        // 有一些事件可能参数字段名有点不同
        if (StringUtils.isBlank(msgType)) {
            msgType = parseText(root, MSG_TYPE);
        }
        callback.setMsgType(msgType);
        callback.setMsgId(parseText(root, MSG_ID));
        callback.setResponseUrl(parseText(root, RESPONSE_URL));
        callback.setFrom(parseFrom(root));
        callback.setAttachment(parseAttachmentItem(root));
        if (callback.getFrom() == null) {
            callback.setFrom(parseFromDialog(root));
        }
        callback.setGetChatInfoUrl(parseText(root, GET_CHAT_INFO_URL));
        callback.setChatId(parseText(root, CHATID));
        if (StringUtils.isBlank(callback.getChatId())) {
            callback.setChatId(parseText(root, CHAT_ID));
        }
        callback.setChatType(parseText(root, CHAT_TYPE));
        callback.setInteraction(parseInteraction(root));
        callback.setText(parseTextContent(root));
        return callback;
    }


    /**
     * 解析Interaction事件
     *
     * @param root
     * @return
     */
    public static Interaction parseInteraction(Element root) {
        NodeList nodeList = root.getElementsByTagName(INTERACTION);

        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        Interaction interaction = new Interaction();
        Element element = (Element) nodeList.item(0);
        interaction.setReportData(parseText(element, REPORT_DATA));
        String inputJson = parseText(element, INPUT_JSON);
        interaction.setInputText(parseText(element, INPUT_TEXT));
        if (!StringUtils.isBlank(inputJson)) {
            interaction.setInputJson(JSONObject.parseObject(inputJson, Map.class));

        }
        return interaction;
    }

    public static String parseText(Element root, String tagName) {
        NodeList nodeList = root.getElementsByTagName(tagName);
        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        return nodeList.item(0).getTextContent();
    }

    /**
     * 解析来源信息
     *
     * @param root
     * @return
     */
    public static FromUser parseFrom(Element root) {
        NodeList nodeList = root.getElementsByTagName(FROM);

        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        FromUser fromUser = new FromUser();
        Element element = (Element) nodeList.item(0);
        fromUser.setName(parseText(element, NAME));
        fromUser.setUserId(parseText(element, USERID));
        fromUser.setAlias(parseText(element, ALIAS));
        return fromUser;
    }

    public static AttachmentItem parseAttachmentItem(Element root) {
        NodeList nodeList = root.getElementsByTagName(ATTACHMENT);
        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        AttachmentItem attachmentItem = new AttachmentItem();
        Element callBackelement = (Element) nodeList.item(0);
        attachmentItem.setCallbackId(parseText(callBackelement, CALLBACK_ID));
        NodeList actionElementNodeList = callBackelement.getElementsByTagName(ACTIONS);
        if (actionElementNodeList == null || actionElementNodeList.item(0) == null) {
            return null;
        }
        Element actionsElement = (Element) actionElementNodeList.item(0);
        ActionItem actionItem = new ActionItem();
        actionItem.setName(parseText(actionsElement, ACTION_NAME));
        actionItem.setType(parseText(actionsElement, ACTION_TYPE));
        actionItem.setValue(parseText(actionsElement, ACTION_VALUE));
        attachmentItem.setActions(actionItem);
        return attachmentItem;
    }

    /**
     * 解析来源信息(对话回调)
     *
     * @param root
     * @return
     */
    public static FromUser parseFromDialog(Element root) {
        NodeList nodeList = root.getElementsByTagName(CAPITAL_FROM);

        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        FromUser fromUser = new FromUser();
        Element element = (Element) nodeList.item(0);
        fromUser.setName(parseText(element, CAPITAL_NAME));
        fromUser.setUserId(parseText(element, CAPITAL_USERID));
        fromUser.setAlias(parseText(element, CAPITAL_ALIAS));
        return fromUser;
    }

    /**
     * 解析与机器人对话内容
     *
     * @param root
     * @return
     */
    public static String parseTextContent(Element root) {
        NodeList nodeList = root.getElementsByTagName(TEXT);

        if (nodeList == null || nodeList.item(0) == null) {
            return null;
        }
        Element item = (Element) nodeList.item(0);
        return parseText(item, CONTENT);
    }

    public enum ChatType {
        SINGLE("single"),
        GROUP("group"),
        BLACKBOARD("blackboard"),
        BLACKBOARD_REPLAY("blackboard_replay");

        private String code;

        ChatType(String code) {
            this.code = code;
        }

        public String getCode() {
            return code;
        }

    }

    @Accessors(chain = true)
    @Getter
    @Setter
    @ToString(callSuper = true)
    public static class FromUser {

        /**
         * 格式:T88990021A
         */
        private String userId;

        /**
         * 格式：中文名
         */
        private String name;

        /**
         * 格式: gaarachen，即rtx
         */
        private String alias;
    }

    @Accessors(chain = true)
    @Getter
    @Setter
    @ToString(callSuper = true)
    public static class AttachmentItem {
        private String callbackId;
        private ActionItem actions;
    }

    @Accessors(chain = true)
    @Getter
    @Setter
    @ToString(callSuper = true)
    public static class ActionItem {
        private String name;
        private String value;
        private String type;
    }

    /**
     * 用户点击的component数据
     */
    @Accessors(chain = true)
    @Getter
    @Setter
    @ToString(callSuper = true)
    public static class Interaction {


        private String inputText;

        /**
         * 点击的component的report_data
         */
        private String reportData;


        private Map<String, String> inputJson;
    }
}
