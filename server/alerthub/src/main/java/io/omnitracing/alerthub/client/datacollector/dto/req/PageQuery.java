/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.datacollector.dto.req;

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
