package io.omnitracing.observation.core.storage.log.model;

import lombok.Data;

import java.util.List;

@Data
public class Facet {

    private List<FieldValueHits> facets;

}
