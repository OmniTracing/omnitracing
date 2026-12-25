package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * @create 2024/4/15 20:38
 * @description
 */
@Data
@AllArgsConstructor
public class LabelsSelectionRespVO {

    private String key;

    private String value;
}
