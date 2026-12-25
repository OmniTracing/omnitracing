package io.omnitracing.observation.core.model.metric;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.omnitracing.observation.core.common.base.BusinessException;
import io.omnitracing.observation.core.common.enums.ErrorCode;
import io.omnitracing.observation.core.common.enums.metric.LabelOperate;
import lombok.Data;
import org.apache.logging.log4j.util.Strings;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @create 2025/10/14 15:38
 * @description TODO
 */
@Data
public class LabelFilter {
    @JsonProperty("label_key")
    private String labelKey;

    @JsonProperty("op")
    private LabelOperate op;

    @JsonProperty("values")
    private List<String> values;

    public LabelFilter(){

    }

    public LabelFilter(String labelKey, LabelOperate op){
        this.labelKey = labelKey;
        this.op = op;
        this.values = new ArrayList<>();
    }

    public LabelFilter(String labelKey, LabelOperate op, List<String> values){
        this.labelKey = labelKey;
        this.op = op;
        this.values = values;
    }

    public LabelFilter(String labelKey, LabelOperate op, String value){
        this.labelKey = labelKey;
        this.op = op;
        this.values = Collections.singletonList(value);
    }

    public String toString(){
        // EXISTS/NEXISTS 不需要 values，直接输出 PromQL 存在性判断
        if (LabelOperate.EXISTS.equals(this.op)) {
            return String.format("%s!=\"\"", labelKey);
        }
        if (LabelOperate.NEXISTS.equals(this.op)) {
            return String.format("%s=\"\"", labelKey);
        }

        if (values.isEmpty()){
            return "";
        }

        if (Strings.isEmpty(labelKey)) {
            throw new BusinessException(ErrorCode.METRIC_LABEL_ERROR.getCode(), "label key 不能为空");
        }

        String labelFilterFormat  = "%s %s '%s'";

        // values去重
        values = values.stream().distinct().collect(Collectors.toList());

        if (values.size() == 1){
            return String.format(labelFilterFormat, labelKey, op.getOp(), values.get(0));
        }

        if (this.op != LabelOperate.RE && this.op != LabelOperate.NRE) {
            throw new BusinessException(ErrorCode.METRIC_LABEL_ERROR.getCode(), "多过滤条件应该用正则匹配");
        }

        String valuesRe = Strings.join(this.values, '|');
        return String.format(labelFilterFormat, labelKey, op.getOp(), valuesRe);
    }
}
