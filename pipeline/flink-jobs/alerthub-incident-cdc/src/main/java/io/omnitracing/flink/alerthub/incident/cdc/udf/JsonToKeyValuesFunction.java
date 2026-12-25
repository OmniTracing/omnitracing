package io.omnitracing.flink.alerthub.incident.cdc.udf;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.flink.table.annotation.DataTypeHint;
import org.apache.flink.table.annotation.FunctionHint;
import org.apache.flink.table.functions.ScalarFunction;
import org.apache.flink.types.Row;

import java.util.ArrayList;
import java.util.List;

@FunctionHint(output = @DataTypeHint("ARRAY<ROW<key STRING, val STRING, labelType STRING>>"))
public class JsonToKeyValuesFunction extends ScalarFunction {

    private final ObjectMapper objectMapper = new ObjectMapper();

    public Row[] eval(String labelsJsonStr) {
        try {
//            Map<String, String> obj = objectMapper.readValue(labelsJsonStr, new TypeReference<Map<String, String>>() {});
//            if (obj != null && !obj.isEmpty()) {
////                List<Label> labelEntries = obj.entrySet().stream().map(
////                        e ->  new Label(e.getKey(), e.getValue())).collect(Collectors.toList());
////                collect(Row.of(objectMapper.writeValueAsString(labelEntries)));
//
//                obj.forEach((key, value) -> collect(Row.of(key, value, "string")));
//            }

            JsonNode rootNode = objectMapper.readTree(labelsJsonStr);
            List<Row> list = new ArrayList<>();
            rootNode.fields().forEachRemaining(entry -> {
                list.add(Row.of(entry.getKey(), entry.getValue().asText(), "string"));
            });

            return list.toArray(new Row[0]);

        } catch (JsonProcessingException e) {
            throw new RuntimeException(e);
        }

    }

}
