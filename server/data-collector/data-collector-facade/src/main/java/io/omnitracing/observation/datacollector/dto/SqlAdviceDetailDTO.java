package io.omnitracing.observation.datacollector.dto;

import com.alibaba.fastjson.annotation.JSONField;
import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * @date 2025/12/9 
 * @description  sql优化建议
 */
@Data
public class SqlAdviceDetailDTO implements Serializable {

    @JSONField(name = "TableName")
    private String tableName;

    @JSONField(name = "TableSchema")
    private String tableSchema;

    @JSONField(name = "Keys")
    private List<Map<String,String>> keys;

}
