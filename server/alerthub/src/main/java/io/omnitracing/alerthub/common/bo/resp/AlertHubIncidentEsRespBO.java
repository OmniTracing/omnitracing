package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

import java.util.List;

/**
 * @create 2024/1/25 20:42
 * @description
 */
@Data
public class AlertHubIncidentEsRespBO {

    private List<AlertHubIncidentEsItemRespBO> labels;
}
