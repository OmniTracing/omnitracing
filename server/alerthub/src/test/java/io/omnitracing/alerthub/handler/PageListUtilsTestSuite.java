package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.util.PageListUtils;
import org.junit.Before;
import org.junit.Test;
import org.junit.jupiter.api.BeforeAll;

import java.util.ArrayList;
import java.util.List;

/**
 * @create 2024/2/28 15:40
 * @description
 */
public class PageListUtilsTestSuite {

    public static List<Integer> dataList = new ArrayList<>();

    @Before
    public void setUp() {
        for (int i = 0; i < 10; i++) {
            dataList.add(i);
        }
    }

    @Test
    public void testPageQuery() {
        for(int i=1;i<10;i++) {
            BasePageData<Integer> pageList = PageListUtils.pageQuery(dataList,i,20);
            System.out.println(JSON.toJSONString(pageList));
        }
    }
}
