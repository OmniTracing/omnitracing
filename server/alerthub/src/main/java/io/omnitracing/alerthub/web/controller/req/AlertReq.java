package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @create 2024/1/18 20:43
 */
@Data
public class AlertReq extends PageQuery implements Serializable {

    /**
     * 告警ID列表
     */
    private List<String> alertids;

    /**
     * 等级，Critical，Info， Warning支持传多个，用逗号分割
     */
    private String severity;

    /**
     * 是否升序，默认按照created_at倒序
     */
    private boolean asc;
    /**
     * 协作空间列表
     */
    private List<Long> channelids;

    /**
     * 集成来源列表
     */
    private List<Long> dataSourceids;
    /**
     * 结束时间，该时间为query的end_time，与告警的end_time无关。实际检索条件为：alert.start_time<=query.end_time and
     * alert.last_time>=query.start_time
     */
    private long endTime;

    /**
     * 处理状态，Triggered,Closed
     * 全部（progress不传）
     * 未关闭（progress传Triggered）
     * 已关闭（progress传Closed）
     */
    private String progress;

    /**
     * 开始时间戳，该时间为query的start_time，与告警的start_time无关。实际检索条件为：alert.start_time<=query.end_time and
     * alert.last_time>=query.start_time
     */
    private long startTime;
    /**
     * 标题筛选，支持精确匹配、正则匹配和通配匹配。以'/'作为前后缀的字符串将被识别为正则。 举例：指定('datacenter' IN ['bj01','sh-*','']) AND
     * ('host' IN
     * '/api-server-\d+/')，可匹配到产生于'bj01'和'sh-01'、'sh-02'三个数据中心并且主机名满足'api-server-\d+'正则的报警事件
     */
    private String title;

}
