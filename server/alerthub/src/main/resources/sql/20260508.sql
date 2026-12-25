CREATE TABLE `hub_history_data_sync_record`
(
    `id`               bigint(20)    NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `task_name`        varchar(255)  NOT NULL COMMENT '任务名称',
    `sync_time`        varchar(32)   NOT NULL COMMENT '同步时间',
    `last_sync_offset` varchar(64)   DEFAULT NULL COMMENT '上一次同步的位点',
    `create_by`        varchar(64)   DEFAULT NULL COMMENT '创建人',
    `update_by`        varchar(64)   DEFAULT NULL COMMENT '修改人',
    `create_at`      datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `create_by`      datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`       bigint(20)    NOT NULL DEFAULT '0' COMMENT '是否删除(0:否,id:是)',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_name` (`task_name`) COMMENT '任务名称唯一索引',
    KEY                `idx_sync_time` (`sync_time`) COMMENT '同步时间索引'
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='历史数据归档同步记录表';
