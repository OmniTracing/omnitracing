package io.omnitracing.alerthub.common.bo.resp;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @date 2025/2/25
 * @description 故障认领人统计future聚合对象
 */
@Data
public class HisIncidentRespondersFutureResultMap {

    private List<HisIncidentRespondersCountRespBO> totalIncidentCountList = new ArrayList<>();
    private List<HisIncidentRespondersCountRespBO> totalNotAckIncidentCountList = new ArrayList<>();
    private List<HisIncidentRespondersDataRespBO> closeTimeResultList = new ArrayList<>();
    private List<HisIncidentRespondersDataRespBO> acktTimeResultList = new ArrayList<>();

}
