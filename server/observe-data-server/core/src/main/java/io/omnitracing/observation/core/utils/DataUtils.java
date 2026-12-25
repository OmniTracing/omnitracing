package io.omnitracing.observation.core.utils;

import static io.omnitracing.observation.core.common.enums.IntervalEnums.*;

public class DataUtils {

    /**
     * step要适应图表最大数据点和查询时间范围
     * @return 秒
     */
    public static int calcStep(int step, int maxDataPoints, long startSeconds, long endSeconds) {
        // 判断step是否超过限制
        int newStep = Long.valueOf(Math.max((endSeconds - startSeconds) / maxDataPoints, step)).intValue();

        // 不超过直接返回
        if (newStep == step){
            return step;
        }

        // 如果超过，选择合适的step
        if (newStep <= ONE_MINUTE.getSecond()) {
            return ONE_MINUTE.getSecond();
        } else if (newStep <= TWO_MINUTE.getSecond()) {
            return TWO_MINUTE.getSecond();
        } else if (newStep <= FIVE_MINUTE.getSecond()) {
            return FIVE_MINUTE.getSecond();
        } else if (newStep <= TEN_MINUTE.getSecond()){
            return TEN_MINUTE.getSecond();
        }else if (newStep <= THIRTY_MINUTE.getSecond()){
            return THIRTY_MINUTE.getSecond();
        }else {
            return SIXTY_MINUTE.getSecond();
        }
    }

}
