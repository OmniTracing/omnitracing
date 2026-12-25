package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;

@Data
public class SnoozeRequest extends BatchIncidentIdsRequest implements Serializable {

    // 1-1440
    private int minutes;

}
