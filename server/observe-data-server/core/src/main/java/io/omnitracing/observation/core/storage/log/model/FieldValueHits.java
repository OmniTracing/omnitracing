package io.omnitracing.observation.core.storage.log.model;

import lombok.Getter;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
public class FieldValueHits {

    private List<ValueHits> values;

}
