package io.omnitracing.alerthub.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Collections;
import java.util.List;

/**
 * @create 2024/1/12 17:19
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class BasePageData<T> {

    public BasePageData(boolean hasNextPage, List<T> items, Long total) {
        this.hasNextPage = hasNextPage;
        this.items = items;
        this.total = total;
    }

    public BasePageData(List<T> items, Integer pageSize, Integer pageNo, Long total) {
        this.items = items;
        this.pageSize = pageSize;
        this.pageNo = pageNo;
        this.total = total;
        if (pageSize > 0) {
            this.hasNextPage = ((int) Math.ceil((double) total / pageSize)) > pageNo;
        }
    }

    /**
     * 是否有下一页
     */
    private boolean hasNextPage;

    /**
     * 数据
     */
    private List<T> items;

    /**
     * 分页大小
     */
    private Integer pageSize;

    /**
     * 当前页
     */
    private Integer pageNo;

    /**
     * 总数
     */
    private Long total;

    public static BasePageData emptyPage() {
        return new BasePageData(false, Collections.emptyList(), 0L);
    }
}
