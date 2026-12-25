package io.omnitracing.alerthub.web.controller.req;

import lombok.Data;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 故障列表检索 Request 对象
 */
@Data
public class IncidentPageSearchRequest extends PageQuery implements Serializable {

    private String incidentId;

    // 业务组 id 列表
    private List<Long> groupIds;

    // 处理状态
    private List<String> progress;

    // 时间区间
    private Long startTime;
    private Long endTime;

    // 处理状态: Triggered,Processing,Closed 全部（progress不传） 未关闭（progress传Triggered,Processing） 待处理（progress传Triggered） 处理中（progress传Processing） 已关闭（progress传Closed）

    // 故障标题 (精准查询)
    private String title;

    // 处理人 id 列表
    private List<String> responderIds;

    // 认领人 id 列表  // TODO 未关联写入 es
    private List<String> ackerIds;

    // 创建人 id 列表
    private List<String> creatorIds;

    // 严重程度 (多选)
    private List<String> severity;

    // Labels (标签筛选)
    private Map<String, String> labels;

}
