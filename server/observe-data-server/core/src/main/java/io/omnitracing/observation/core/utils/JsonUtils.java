package io.omnitracing.observation.core.utils;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectWriter;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.ser.FilterProvider;
import com.fasterxml.jackson.databind.ser.impl.SimpleBeanPropertyFilter;
import com.fasterxml.jackson.databind.ser.impl.SimpleFilterProvider;
import com.fasterxml.jackson.datatype.jdk8.Jdk8Module;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.module.paramnames.ParameterNamesModule;
import com.google.common.base.Preconditions;
import io.micrometer.core.instrument.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @create 2025/10/16 10:50
 * @description TODO
 */
public class JsonUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    static {
        // 未知属性不报错
        OBJECT_MAPPER.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        // 当属性为null时不参与序列化
        OBJECT_MAPPER.setSerializationInclusion(JsonInclude.Include.NON_NULL);
        // 遇到空对象不抛异常
        OBJECT_MAPPER.configure(SerializationFeature.FAIL_ON_EMPTY_BEANS, false);
        // Java8日期时间类支持
        OBJECT_MAPPER.registerModule(new ParameterNamesModule())
                .registerModule(new Jdk8Module())
                .registerModule(new JavaTimeModule());
    }

    /**
     * json转object
     *
     * @param json json字符串
     * @param clazz 被转对象的类型
     * @param <T> 通配符
     * @return string
     */
    public static <T> T toObject(String json, Class<T> clazz) {
        try {
            if (StringUtils.isBlank(json)) {
                return null;
            }
            Preconditions.checkNotNull(clazz);
            if (clazz == String.class) {
                return (T) json;
            }
            return OBJECT_MAPPER.readValue(json, clazz);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }


    /**
     * 通过typeReference和json转对象
     *
     * @param json json串
     * @param typeReference 类型
     * @param <T> 通配符
     * @return 对象
     */
    public static <T> T toObject(String json, TypeReference<T> typeReference) {
        try {
            if (StringUtils.isBlank(json)) {
                return null;
            }
            Preconditions.checkNotNull(typeReference);
            return OBJECT_MAPPER.readValue(json, typeReference);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * bytes转对象
     *
     * @param bytes json二进制数组
     * @param clazz 被转对象的类型
     * @param <T> 通配符
     * @return string
     */
    public static <T> T toObject(byte[] bytes, Class<T> clazz) {
        try {
            if (bytes == null || bytes.length <= 0) {
                return null;
            }
            Preconditions.checkNotNull(clazz);
            return OBJECT_MAPPER.readValue(bytes, clazz);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * bytes转对象
     *
     * @param bytes json二进制数组
     * @param reference
     * @param <T> 通配符
     * @return string
     */
    public static <T> T toObject(byte[] bytes, TypeReference<T> reference) {
        try {
            if (bytes == null || bytes.length <= 0) {
                return null;
            }
            Preconditions.checkNotNull(reference);
            return OBJECT_MAPPER.readValue(bytes, reference);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * json转list
     *
     * @param json json字符串
     * @param clazz 被转对象的类
     * @param <T> 被转对象的类型
     * @return 列表
     */
    public static <T> List<T> toList(String json, Class<T> clazz) {
        try {
            if (StringUtils.isBlank(json)) {
                return null;
            }
            Preconditions.checkNotNull(clazz);
            return OBJECT_MAPPER.readValue(json, OBJECT_MAPPER.getTypeFactory().constructCollectionType(List.class, clazz));
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * json转set
     *
     * @param json json字符串
     * @param clazz 被转对象的类型
     * @param <T> 通配符
     * @return string
     */
    public static <T> Set<T> toSet(String json, Class<T> clazz) {
        try {
            if (StringUtils.isBlank(json)) {
                return null;
            }
            Preconditions.checkNotNull(clazz);
            return OBJECT_MAPPER.readValue(json, OBJECT_MAPPER.getTypeFactory().constructCollectionType(Set.class, clazz));
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * json转map
     *
     * @param json json字符串
     * @param keyClass key类型
     * @param valueClass value类型
     * @param <K> 键类型
     * @param <V> 值类型
     * @return map
     */
    public static <K, V> Map<K, V> toMap(String json, Class<K> keyClass, Class<V> valueClass) {
        try {
            if (StringUtils.isBlank(json)) {
                return null;
            }
            Preconditions.checkNotNull(keyClass);
            Preconditions.checkNotNull(valueClass);
            return OBJECT_MAPPER.readValue(json, OBJECT_MAPPER.getTypeFactory().constructParametricType(Map.class, keyClass, valueClass));
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * 对象转json
     *
     * @param object 被转换的对象
     * @return 对象的json字符串
     */
    public static String toString(Object object) {
        if (object == null) {
            return "";
        }
        if (object instanceof String) {
            return (String) object;
        }
        try {
            return OBJECT_MAPPER.writeValueAsString(object);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    public static String toString(Object object, boolean pretty) {
        return pretty ? toPrettyString(object) : toString(object);
    }

    /**
     * 对象转带缩进的json
     *
     * @param object 被转换的对象
     * @return 对象的json字符串
     */
    public static String toPrettyString(Object object) {
        if (object == null) {
            return "";
        }
        try {
            return OBJECT_MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(object);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * 对象转json，支持过滤器
     * @param object
     * @param filter
     * @return
     */
    public static String toString(Object object, FilterProvider filter){
        ObjectWriter writer = OBJECT_MAPPER.writer(filter);
        if (object == null) {
            return "";
        }
        if (object instanceof String) {
            return (String) object;
        }
        try {
            return writer.writeValueAsString(object);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /**
     * 对象转字符串，过滤字段名
     * @param object
     * @param filterName @JsonFilter("xx") filter名称
     * @param filterFields 需要过滤的字段名集合
     * @return
     */
    public static String toStringWithFilterFields(Object object, String filterName, Set<String> filterFields){
        FilterProvider filter = new SimpleFilterProvider()
                .addFilter(filterName, SimpleBeanPropertyFilter.serializeAllExcept(filterFields));
        return toString(object, filter);
    }

    /**
     * 对象转字符串，打印所有字段
     * @param object
     * @param filterName @JsonFilter("xx") filter名称
     * @return
     */
    public static String toStringWithAllFieldFilter(Object object, String filterName){
        FilterProvider filter = new SimpleFilterProvider()
                .addFilter(filterName, SimpleBeanPropertyFilter.serializeAll());
        return toString(object, filter);
    }

    /**
     * json转jsonNode
     * @param json json字符串
     * @return jsonnode
     */
    public static JsonNode toJsonNode(String json) {
        if (StringUtils.isBlank(json)) {
            return null;
        }
        try {
            return OBJECT_MAPPER.readTree(json);
        } catch (Exception e) {
            throw new JsonException(e);
        }
    }

    /***
     * 判断字符串是否合格的json格式
     * @param json json字符串
     * @return
     */
    public static boolean isJson(String json) {
        try {
            toJsonNode(json);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /**
     * json序列化,或者反序列化发生的异常
     */
    public static class JsonException extends RuntimeException {
        private JsonException() {}

        private JsonException(String message) {
            super(message);
        }

        private JsonException(String message, Throwable cause) {
            super(message, cause);
        }

        private JsonException(Throwable cause) {
            super(cause);
        }

        private JsonException(String message, Throwable cause, boolean enableSuppression,
                              boolean writableStackTrace) {
            super(message, cause, enableSuppression, writableStackTrace);
        }
    }

}
