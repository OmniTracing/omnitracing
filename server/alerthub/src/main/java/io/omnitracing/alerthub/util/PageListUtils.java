package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.model.BasePageData;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.List;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/2/28 15:27
 * @description List基于本地内存做分页实现效果
 */
public class PageListUtils<T> {

    public static <T> BasePageData<T> pageQuery(List<T> dataList, int page, int pageSize) {
        if (CollectionUtils.isEmpty(dataList)) {
            return BasePageData.emptyPage();
        }
        AssertUtils.isTrue(page > 0 && pageSize > 0, PARAM_ERROR.getMessage());
        int size = dataList.size();
        int beginIndex = (page - 1) * pageSize;
        int endIndex = (page) * pageSize;
        if (beginIndex > size) {
            return new BasePageData<>(false, Collections.emptyList(), (long) dataList.size());
        }
        List<T> pageDataList;
        if (endIndex > size) {
            pageDataList = dataList.subList(beginIndex, size);
            return new BasePageData<>(false, pageDataList, (long) dataList.size());
        } else {
            pageDataList = dataList.subList(beginIndex, endIndex);
            return new BasePageData<>(true, pageDataList, (long) dataList.size());
        }
    }
}
