package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;
import lombok.experimental.Accessors;

import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/17 11:36
 */
@Data
@Accessors(chain = true)
public class IncidentAlertVO {

    /**
     * 告警ID
     */
    private String alertId;

    /**
     * 严重程度
     */
    private String severity;

    /**
     * 告警状态
     */
    private String status;

    /**
     * 人工结束处理时间，关闭不影响告警恢复
     */
    private Long closeTime;
    /**
     * 创建时间，数据库记录的创建时间，一般和start_time想同
     */
    private long createdAt;
    /**
     * 集成ID
     */
    private long dataSourceId;
    /**
     * 集成名称
     */
    private String dataSourceName;
    /**
     * 集成关联ID
     */
    private String dataSourceRefid;
    /**
     * 集成类型
     */
    private String dataSourceType;
    /**
     * 描述
     */
    private String description;
    /**
     * 告警结束时间，当告警恢复时，进行更新。自动恢复，告警将自动关闭，会同时更新close_time
     */
    private Long endTime;
    /**
     * 累计聚合事件数量
     */
    private Long eventCnt;
    /**
     * 关联事件
     */
    private List<AlertEventVO> events;
    /**
     * 关联故障
     */
    private IncidentInfoVO incident;
    /**
     * 标签列表
     */
    private Map<String, String> labels;
    /**
     * 上次合并事件时间，仅当合入新告警事件时，进行更新，不同于updated_at
     */
    private long lastTime;
    /**
     * 处理进度
     */
    private String progress;

    /**
     * 处理人ID
     */
    private String responderid;
    /**
     * 首次触发时间，告警可能频繁发生与恢复，该值为首次触发时间
     */
    private long startTime;
    /**
     * 标题
     */
    private String title;
    /**
     * 标题规则
     */
    private String titleRule;
    /**
     * 更新时间，数据库记录的更新时间，和last_time不同，手动或自动更新告警，该字段都会进行更新
     */
    private long updatedAt;

    /**
     * 是否恢复
     * 0：未恢复
     * 1：恢复
     */
    private int isRecovered;

    /**
     * 恢复时间
     */
    private long recoverTime;

    public void build(AlertInfoVO vo) {
        if (vo == null) {
            return;
        }
        this.setAlertId(vo.getAlertId())
                .setStatus(vo.getStatus())
                .setSeverity(vo.getSeverity())
                .setCloseTime(vo.getCloseTime())
                .setCreatedAt(vo.getCreateAt().getTime())
                .setDataSourceId(vo.getDatasourceId())
                .setDataSourceRefid(vo.getDatasourceRefId())
                .setDescription(vo.getDescription())
                .setEndTime(vo.getCloseTime())
                .setEventCnt(vo.getEventCnt())
                .setEvents(vo.getEvents())
                .setLastTime(vo.getLastTime())
                .setProgress(vo.getProgress())
                .setResponderid(vo.getResponderId())
                .setStartTime(vo.getStartTime())
                .setTitle(vo.getTitle())
                .setUpdatedAt(vo.getUpdateAt().getTime())
                .setRecoverTime(vo.getRecoverTime())
                .setIsRecovered(vo.getIsRecovered())
        ;
    }
}
