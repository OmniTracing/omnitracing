package io.omnitracing.observation.core.web.request;

import lombok.Data;

import java.io.Serializable;

@Data
public class LogQueryBaseRequest implements Serializable {

    // TODO 替换为结构化查询对象
    protected String query;

    protected Long start;

    protected Long end;

    @Override
    public String toString() {
        return "LogQueryBaseRequest{" +
                "query='" + query + '\'' +
                ", start=" + start +
                ", end=" + end +
                '}';
    }
}
