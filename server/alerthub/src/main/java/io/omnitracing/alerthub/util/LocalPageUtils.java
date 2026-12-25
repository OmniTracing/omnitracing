package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.model.BasePageData;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * @create 2024/4/17 10:31
 * @description 基于本地内存实现的分页工具
 */
public class LocalPageUtils {

    /**
     * 本地内存的分页工具
     *
     * @param sourceList
     * @param page
     * @param pageSize
     * @param <T>
     * @return
     */
    public static <T> BasePageData<T> subList(List<T> sourceList, int page, int pageSize) {
        if (CollectionUtils.isEmpty(sourceList)) {
            return BasePageData.emptyPage();
        }
        int total = sourceList.size();
        if (page <= 0 || pageSize <= 0) {
            return BasePageData.emptyPage();
        }
        int startIndex = (page - 1) * pageSize;
        if (startIndex > total) {
            return BasePageData.emptyPage();
        }
        int endIndex = page * pageSize > total ? total : page * pageSize;
        List<T> currentPageData = sourceList.subList(startIndex, endIndex);
        return new BasePageData(endIndex < total, currentPageData, (long) total);
    }

    /**
     * 本地内存做分页，并且支持模糊查询
     *
     * @param sourceList
     * @param page
     * @param pageSize
     * @param predicate
     * @param <T>
     * @return
     */
    public static <T> BasePageData<T> subListAndFuzzySearch(List<T> sourceList, int page, int pageSize, Predicate<T> predicate) {
        if (CollectionUtils.isEmpty(sourceList)) {
            return BasePageData.emptyPage();
        }
        List<T> resultList = sourceList.stream().filter(predicate).collect(Collectors.toList());
        return subList(resultList, page, pageSize);
    }
}
