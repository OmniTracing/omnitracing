package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;

@Data
public class LabelKeysQuery implements Serializable {


    private long startTime;
    private long endTime;


}
