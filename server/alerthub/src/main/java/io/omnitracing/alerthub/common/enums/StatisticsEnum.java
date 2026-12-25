package io.omnitracing.alerthub.common.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * @create 2024/3/29 15:57
 * @description
 */
@Getter
@AllArgsConstructor
public enum StatisticsEnum {

    MTTR_P50(1,"MTTR(AVG)"),
    MTTR_P90(2,"MTTR(MAX)"),
    MTTA_P50(3,"MTTA(AVG)"),
    MTTA_P90(4,"MTTA(MAX)"),
    MTTD_P50(5,"MTTD(AVG)"),
    MTTD_P90(6,"MTTD(MAX)"),
    DENOISY_RATE(7,"降噪比")
    ;

    Integer id;
    String name;

}
