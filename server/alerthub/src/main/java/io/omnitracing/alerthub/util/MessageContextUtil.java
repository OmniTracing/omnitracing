package io.omnitracing.alerthub.util;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;

import java.util.*;

/**
 * @create 2024/1/17 11:32
 * @description
 */
@Slf4j
public class MessageContextUtil {

    private final static String NOTIFY_USER = "mdNotifyUser";
    private final static String DURATION = "duration";


    /**
     * 构建发送消息通知的参数map
     *
     * @param activeIncident
     * @param receiverList
     * @return
     */
    public static Map<String,String> buildExtContentMap(ActiveIncident activeIncident, List<String> receiverList) {
        Map<String, String> resultMap = new HashMap<>();
        Map<String, Object> incident = (Map<String, Object>) JSON.toJSON(activeIncident);
        for (String key : incident.keySet()) {
            resultMap.put(key, String.valueOf(incident.get(key)));
        }
        long duration = activeIncident.getLastTime() - activeIncident.getStartTime();
        resultMap.put(DURATION, String.valueOf(duration));
        return buildExtContentMap(resultMap,receiverList);
    }

    public static Map<String,String> buildExtContentMap(Map<String,String> contentMap,List<String> receiverList) {
        StringJoiner stj = new StringJoiner(" ");
        for (String receiverName : receiverList) {
            stj.add("<@" + receiverName + ">");
        }
        contentMap.put(NOTIFY_USER, stj.toString());
        log.info("[MessageContextUtil] 参数：{}",JSON.toJSONString(contentMap));
        return contentMap;
    }


}
