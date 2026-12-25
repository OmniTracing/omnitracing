package io.omnitracing.flink.jaeger.trace.processor.model.jaeger;

import lombok.Data;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

/**
 * @date 2025/3/5
 * @description 新创建一个对象，减少不需要的字段，降低网络传输的体积大小
 */
@Data
public class Span {

    private String traceId;
    private String spanId;
    private List<SpanReference> references;
    private List<Tag> tags;
    private SpanProcess process;
    private String namespace;

    public String getTagValue(String tagName) {
        if(tags==null) {
            return null;
        }
        for (Tag tag : tags) {
            if (tag.getKey().equals(tagName)) {
                return tag.getVStr();
            }
        }
        return null;
    }

    public String getTagValue(String tagName, String defaultValue) {
        String value = getTagValue(tagName);
        return StringUtils.isBlank(value) ? defaultValue : value;
    }

    public Long getTagLongValue(String tagName) {
        for (Tag tag : tags) {
            if (tag.getKey().equals(tagName)) {
                return tag.getVInt64();
            }
        }
        return null;
    }

    public boolean isDbSystem() {
        return StringUtils.isNotBlank(this.getTagValue("db.system"));
    }

}
