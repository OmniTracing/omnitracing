package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;

@Data
public class BatchIncidentIdsRequest implements Serializable {

    private String[] incidentIds;

}
