package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.util.TimeUtils;
import io.omnitracing.alerthub.util.DateUtil;
import org.junit.Test;

import java.util.Date;

/**
 * @create 2024/3/29 16:14
 * @description
 */
public class TestTimeUtils {

    @Test
    public void testSecond() {
        System.out.println(TimeUtils.secondsToTime(1.0));
        System.out.println(TimeUtils.secondsToTime(59.0));
        System.out.println(TimeUtils.secondsToTime(61.0));
        System.out.println(TimeUtils.secondsToTime(120.0));
        System.out.println(TimeUtils.secondsToTime(3600.0));
        System.out.println(TimeUtils.secondsToTime((double) (3600 * 2)));
        System.out.println(TimeUtils.secondsToTime((double) (3600 * 2 + 100)));
        System.out.println(TimeUtils.secondsToTime((double) (3600 * 24 + 100)));
        System.out.println(TimeUtils.secondsToTime((double) (3600 * 24 * 3 + 9999)));
        System.out.println(TimeUtils.secondsToTime((double) (3600 * 24 * 10 + 7000)));
        System.out.println(TimeUtils.secondsToTime((double) 0));
        System.out.println(TimeUtils.secondsToTime((double) 0.1823));
        System.out.println(TimeUtils.secondsToTime((double) 0.2323345234));
        System.out.println(TimeUtils.secondsToTime((double) 0.18231927389162784678123));
        System.out.println(TimeUtils.secondsToTime(null));
    }

    @Test
    public void testTime() {
        long startTime= 1737863183;
        long endTime= 1740541583;
        String startTimeStr = DateUtil.formatDate(new Date(startTime * 1000));
        String endTimeStr = DateUtil.formatDate(new Date(endTime * 1000));
        System.out.println(startTimeStr);
        System.out.println(endTimeStr);
    }
}
