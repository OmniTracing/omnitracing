package io.omnitracing.common.util;

import com.alibaba.fastjson.JSON;

import java.util.Collections;
import java.util.List;

/**
 * JSON 序列化工具类
 */
public class JsonUtils {

    public static String toString(Object obj) {
        if (obj == null) {
            return null;
        }
        return JSON.toJSONString(obj);
    }

    public static <T> List<T> toList(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            return Collections.emptyList();
        }
        return JSON.parseArray(json, clazz);
    }

    public static <T> T toObject(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        return JSON.parseObject(json, clazz);
    }
}
