package io.omnitracing.observation.core.storage.log.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
public class FieldValues {

    @JsonProperty("field_name")
    private String fieldName;

    private List<ValueHits> values;

}
