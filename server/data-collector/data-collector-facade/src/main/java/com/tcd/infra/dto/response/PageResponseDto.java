package com.tcd.infra.dto.response;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * 分页响应结构体
 */
public class PageResponseDto<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private int pageNo = 1;
    private int pageSize = 10;
    private int totalCount = 0;
    private List<T> content = Collections.emptyList();
    private String code = "200";
    private String message = "success";

    public PageResponseDto() {
    }

    public PageResponseDto(int pageNo, int pageSize, int totalCount, List<T> content) {
        this.pageNo = pageNo;
        this.pageSize = pageSize;
        this.totalCount = totalCount;
        this.content = content;
    }

    public int getPageNo() {
        return pageNo;
    }

    public void setPageNo(int pageNo) {
        this.pageNo = pageNo;
    }

    public int getPageSize() {
        return pageSize;
    }

    public void setPageSize(int pageSize) {
        this.pageSize = pageSize;
    }

    public int getTotalCount() {
        return totalCount;
    }

    public void setTotalCount(int totalCount) {
        this.totalCount = totalCount;
    }

    public List<T> getContent() {
        return content;
    }

    public void setContent(List<T> content) {
        this.content = content;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public boolean isSuccess() {
        return "200".equals(this.code) || "0".equals(this.code);
    }
}
