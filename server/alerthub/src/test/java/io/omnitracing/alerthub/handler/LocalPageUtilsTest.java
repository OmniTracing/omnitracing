package io.omnitracing.alerthub.handler;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.util.LocalPageUtils;
import org.junit.Assert;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/**
 * @create 2024/4/17 10:37
 * @description
 */
public class LocalPageUtilsTest {

    private List<Integer> idList = new ArrayList<>();
    private List<String> contentList = new ArrayList<>();

    @Before
    public void setUp() {
        for (int i = 0; i < 10; i++) {
            idList.add(i);
        }
        for (int i = 0; i < 10; i++) {
            contentList.add(i + "-item");
        }
    }

    @Test
    public void testSubList() {
        BasePageData<Integer> basePageData = LocalPageUtils.subList(idList, 1, 10);
        System.out.println(basePageData.getItems());
        Assert.assertTrue(basePageData.isHasNextPage());
        Assert.assertTrue(basePageData.getItems() != null);
        Assert.assertTrue(basePageData.getTotal() == 100);
    }

    @Test
    public void testNotFullPage() {
        for (int i = 1; i <= 11; i++) {
            BasePageData<Integer> basePageData = LocalPageUtils.subList(idList, i, 10);
            System.out.println(JSON.toJSONString(basePageData));
        }
    }

    @Test
    public void testErrorPageSize() {
        for (int i = 1; i <= 3; i++) {
            BasePageData<Integer> basePageData = LocalPageUtils.subList(idList, i, -1);
            Assert.assertTrue(basePageData.isHasNextPage() == false);
            Assert.assertTrue(basePageData.getItems().isEmpty());
        }
    }

    @Test
    public void testEndPage() {
        for (int i = 1; i <= 11; i++) {
            BasePageData<Integer> basePageData = LocalPageUtils.subList(idList, i, 3);
            System.out.println(JSON.toJSONString(basePageData));
        }
    }


    @Test
    public void testFuzzySearch() {
        for(int i=1;i<7;i++) {
            BasePageData<String> resultPage = LocalPageUtils.subListAndFuzzySearch(contentList, i, 3, new Predicate<String>() {
                @Override
                public boolean test(String input) {
                    return input.contains("-item");
                }
            });
            System.out.println(JSON.toJSONString(resultPage));
        }
    }

}
