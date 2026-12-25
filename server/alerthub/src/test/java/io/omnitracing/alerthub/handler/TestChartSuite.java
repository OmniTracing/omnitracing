package io.omnitracing.alerthub.handler;

import org.junit.Test;

import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.List;

/**
 * @create 2024/2/26 10:22
 * @description 统计图相关测试用例
 */
public class TestChartSuite {


    @Test
    public void testTransform() {
        List<Double> timeList = Arrays.asList(1.7088948E9,1.7088984E9,1.708902E9,1.7089056E9,1.7089092E9,1.7089128E9);
        //方式A：
        for (Double num : timeList) {
            String str=new BigDecimal(num).toString();
            System.out.println(str);
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            String dateStr = simpleDateFormat.format(new Date(Long.parseLong(str) * 1000));
            System.out.println(dateStr);
        }
    }

}
