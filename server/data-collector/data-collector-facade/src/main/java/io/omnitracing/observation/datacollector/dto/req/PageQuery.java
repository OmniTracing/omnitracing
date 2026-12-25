package io.omnitracing.observation.datacollector.dto.req;

import java.io.Serializable;

/**
 * @create 2024/11/26 17:32
 */
public class PageQuery implements Serializable {

    private static final Integer SIZE_LIMITATION = 100;

    private Integer pageNo = 1;
    private Integer pageSize = 10;

    public PageQuery() {
    }

    public PageQuery(Integer pageNo, Integer pageSize) {
        setPageNo(pageNo);
        setPageSize(pageSize);
    }

    public void setPageSize(Integer pageSize) {
        if (pageSize != null && pageSize > SIZE_LIMITATION) {
            this.pageSize = SIZE_LIMITATION;
            return;
        }
        this.pageSize = pageSize;
    }

    public Integer getPageSize() {
        return this.pageSize == null ? SIZE_LIMITATION : pageSize;
    }

    public Integer getPageNo() {
        return this.pageNo;
    }

    public void setPageNo(Integer pageNo) {
        if (pageNo == null || pageNo < 1) {
            pageNo = 1;
        }
        this.pageNo = pageNo;
    }

    public Long getLimitStart() {
        return (long)this.getPageSize() * ((long)this.getPageNo() - 1L);
    }
}
