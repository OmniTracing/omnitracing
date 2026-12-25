package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

/**
 * @date 2025/6/26
 * @description 故障top排行榜
 */
@Data
public class TopFreqAlertRespVO {

    private long cnt;

    private String title;
}
