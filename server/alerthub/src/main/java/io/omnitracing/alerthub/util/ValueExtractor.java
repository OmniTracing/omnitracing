package io.omnitracing.alerthub.util;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.Maps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Map;

import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;

public class ValueExtractor {

    private static final Logger log = LoggerFactory.getLogger(ValueExtractor.class);

    private static final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 提取对象中的属性值, 通过KV的方式返回, 不存在的属性值默认为空字符串
     */
    public static Map<String, String> extractValues(Object obj, List<String> keys) {
        Map<String, String> result = Maps.newHashMap();
        if (obj == null || keys == null || keys.isEmpty()) {
            return result;
        }

        try {
            JsonNode treeNode = objectMapper.valueToTree(obj);
            for (String key : keys) {
                if (isBlank(key))
                    continue;
                JsonNode target;
                if (key.startsWith("labels.")) {
                    target = treeNode.path("labels").path(key.substring(7));
                } else {
                    target = treeNode.path(key);
                }
                if (target != null && target.isValueNode() && isNotBlank(target.asText())) {
                    result.put(key, target.asText());
                }
            }
        } catch (Throwable ignore) {
            // code field not exists
            log.error("[ValueExtractor] Failed extract value from event: {}", obj);
        }
        return result;
    }

    public static boolean strictMatch(Map<String, String> extractedKVs, String[] equals) {
        for (String eq : equals) {
            if (eq == null) {
                continue;
            }
            if (isBlank(extractedKVs.get(eq))) {
                return false;
            }
        }
        return true;
    }

}
