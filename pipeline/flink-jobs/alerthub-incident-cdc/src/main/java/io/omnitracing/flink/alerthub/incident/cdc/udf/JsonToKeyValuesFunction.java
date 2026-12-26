package io.omnitracing.flink.alerthub.incident.cdc.udf;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.flink.table.annotation.DataTypeHint;
import org.apache.flink.table.annotation.FunctionHint;
import org.apache.flink.table.functions.ScalarFunction;
import org.apache.flink.types.Row;

import java.util.ArrayList;
import java.util.List;

@Slf4j
@FunctionHint(output = @DataTypeHint("ARRAY<ROW<`key` STRING, val STRING, labelType STRING>>"))
public class JsonToKeyValuesFunction extends ScalarFunction {

    private static final long serialVersionUID = 1L;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    public Row[] eval(String labelsJsonStr) {
        if (labelsJsonStr == null || labelsJsonStr.isBlank()) {
            return new Row[0];
        }
        try {
            JsonNode rootNode = OBJECT_MAPPER.readTree(labelsJsonStr);
            if (rootNode == null || !rootNode.isObject()) {
                return new Row[0];
            }
            List<Row> list = new ArrayList<>();
            rootNode.fields().forEachRemaining(entry ->
                    list.add(Row.of(entry.getKey(), entry.getValue().asText(), "string")));
            return list.toArray(new Row[0]);
        } catch (Exception e) {
            log.warn("Failed to parse labels JSON: {}", e.getMessage());
            return new Row[0];
        }
    }
}
