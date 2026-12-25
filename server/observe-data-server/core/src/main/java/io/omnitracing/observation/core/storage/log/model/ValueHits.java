package io.omnitracing.observation.core.storage.log.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.Setter;

@Setter
@Getter
public class ValueHits {

    @JsonProperty
    @JsonAlias({"field_value", "value"})
    private String value;
    private long hits;

    public ValueHits() {
    }

    public ValueHits(String value, long hits) {
        this.value = value;
        this.hits = hits;
    }

}
