CREATE TABLE IF NOT EXISTS `obs_ai_alert_record`
(
    `id`              bigint(20)   NOT NULL AUTO_INCREMENT,
    `alert_event_id`  varchar(64)  NOT NULL,
    `incident_id`     varchar(64)  DEFAULT NULL,
    `source`          varchar(64)  NOT NULL,
    `severity`        varchar(32)  DEFAULT NULL,
    `service_name`    varchar(128) DEFAULT NULL,
    `title`           varchar(255) DEFAULT NULL,
    `summary`         varchar(1024) DEFAULT NULL,
    `raw_message`     mediumtext   NOT NULL,
    `parse_error_msg` varchar(512) DEFAULT NULL,
    `created_at`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`      datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_obs_ai_alert_event` (`alert_event_id`),
    KEY `idx_obs_ai_alert_incident_id` (`incident_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='告警接入幂等主表';

CREATE TABLE IF NOT EXISTS `obs_ai_analysis_user_record`
(
    `id`          int(11) unsigned NOT NULL AUTO_INCREMENT,
    `incident_id` varchar(60) NOT NULL,
    `username`    varchar(20) NOT NULL,
    `session_id`  bigint(20)  DEFAULT NULL,
    `created_at`  datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_incident_username` (`incident_id`, `username`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='用户-故障诊断咨询记录表';

CREATE TABLE IF NOT EXISTS `obs_ai_diagnosis_conversation`
(
    `id`                 bigint(20) NOT NULL AUTO_INCREMENT,
    `message_id`         varchar(128)        DEFAULT NULL COMMENT 'Knot 远端 message_id(流结束时回填)',
    `ai_conversation_id` varchar(64)         DEFAULT NULL COMMENT 'Knot平台返回的conversation_id',
    `conversation_type`  varchar(16)         DEFAULT NULL COMMENT '对话类型: TEAM/PERSONAL',
    `full_content`       mediumtext NOT NULL COMMENT '完整 AG-UI 协议对话 JSON(事件有序数组)',
    `content_size`       int(11) DEFAULT NULL COMMENT 'full_content 字节数',
    `created_by`         varchar(20)         DEFAULT NULL COMMENT '创建人',
    `created_at`         datetime   NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY   `idx_obs_ai_conversation_created` (`created_at`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='第三方ai对话记录表(每会话每轮一行)';

CREATE TABLE IF NOT EXISTS `obs_ai_diagnosis_decision_record`
(
    `id`               bigint(20)   NOT NULL AUTO_INCREMENT,
    `alert_event_id`   varchar(64)  DEFAULT NULL COMMENT '原始告警id(解析失败时可空)',
    `incident_id`      varchar(64)  DEFAULT NULL COMMENT '故障id',
    `decision`         varchar(32)  NOT NULL COMMENT 'TRIGGER/REUSE/IGNORE/LIMITED/DEGRADED',
    `hit_rule_id`      bigint(20)   DEFAULT NULL COMMENT '命中规则id',
    `skip_reason_code` varchar(64)  DEFAULT NULL COMMENT '跳过/限流/降级原因码',
    `skip_reason_desc` varchar(255) DEFAULT NULL COMMENT '跳过原因描述',
    `linked_conversation_id` varchar(64) DEFAULT NULL COMMENT 'REUSE 决策关联的已有 AI conversation ID',
    `created_at`       datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_obs_ai_decision_alert_event_id` (`alert_event_id`),
    KEY `idx_obs_ai_decision_incident_id` (`incident_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='原始告警决策结果审计表';

CREATE TABLE IF NOT EXISTS `obs_ai_diagnosis_rule`
(
    `id`          bigint(20)    NOT NULL AUTO_INCREMENT,
    `policy_type` varchar(32)   NOT NULL DEFAULT 'TRIGGER_RULE' COMMENT '策略类型:运行时使用 TRIGGER_RULE;保留字段兼容历史数据',
    `name`        varchar(128)  NOT NULL,
    `enabled`     tinyint(1)    NOT NULL DEFAULT '1',
    `priority`    int(11)       NOT NULL DEFAULT '100',
    `conditions`  mediumtext    DEFAULT NULL COMMENT '条件组 JSON: {"logicOp":"AND","conditions":[{"key":"severity","oper":"IN","vals":["critical"]}]};logicOp=AND/OR,oper 取 common MatchConditionOperEnum name',
    `action`      varchar(32)   NOT NULL COMMENT '动作:skip/proceed',
    `description` varchar(512)  DEFAULT NULL,
    `created_at`  datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  datetime      NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_obs_ai_diagnosis_rule_type` (`policy_type`, `enabled`, `priority`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='诊断触发规则配置表';

CREATE TABLE IF NOT EXISTS `obs_ai_incident_analysis_record`
(
    `id`                     bigint(20)   NOT NULL AUTO_INCREMENT,
    `ai_conversation_id`     varchar(64)  DEFAULT NULL COMMENT 'AI 对话id(冗余自 session_relation.conversation_id)',
    `ai_session_id`          varchar(64)  DEFAULT NULL COMMENT '和第三方平台的AI对话记录id',
    `ai_analysis_status`     varchar(32)  NOT NULL DEFAULT 'PENDING' COMMENT '诊断生命周期状态(PENDING/RUNNING/DONE/FAILED/CANCELLED/LIMITED/SKIPPED/DEGRADED)',
    `incident_id`            varchar(64)  NOT NULL COMMENT '故障id',
    `hit_rule_id`            bigint(20)   DEFAULT NULL COMMENT '决策命中的规则 ID(规则维度并发限流键);NULL=未命中规则,出队时跳过规则维度并发判定',
    `analysis_summary`       text         DEFAULT NULL COMMENT '分析摘要',
    `simplification_summary` json         DEFAULT NULL COMMENT '简化后的对话内容',
    `started_at`             datetime     DEFAULT NULL COMMENT '开始生成时间',
    `completed_at`           datetime     DEFAULT NULL COMMENT '完成时间',
    `remote_message_id`      varchar(64)  DEFAULT NULL COMMENT 'Knot message_id(完成时回填)',
    `error_code`             varchar(64)  DEFAULT NULL,
    `error_message`          varchar(512) DEFAULT NULL,
    `retry_count`            int(11)      NOT NULL DEFAULT '0' COMMENT 'Agent 任务重试次数(合并自 agent_task)',
    `lock_version`           int(11)      NOT NULL DEFAULT '0' COMMENT '乐观锁出队版本号(合并自 agent_task)',
    `lease_owner`            varchar(128) DEFAULT NULL COMMENT '持锁者标识(机器/进程)(合并自 agent_task)',
    `lease_expires_at`       datetime     DEFAULT NULL COMMENT '租约到期时间(合并自 agent_task)',
    `created_at`             datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`             datetime     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`             bigint(20)   NOT NULL DEFAULT '0' COMMENT '逻辑删除',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_incident_id` (`incident_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='故障诊断分析记录(诊断状态+报告+Agent调度字段)';

CREATE TABLE IF NOT EXISTS `obs_ai_message_record`
(
    `id`          bigint(20) unsigned  NOT NULL AUTO_INCREMENT COMMENT '自增主键ID',
    `message_id`  varchar(64)          NOT NULL COMMENT '消息唯一id',
    `session_id`  bigint(20) unsigned  NOT NULL COMMENT '故障AI会话ID',
    `sender_type` varchar(32)          NOT NULL COMMENT 'USER/AI',
    `sender`      varchar(32)          DEFAULT NULL COMMENT '用户发送时为用户名，AI发送时为Knot',
    `seq_no`      int(10) unsigned     NOT NULL COMMENT '线程内消息序号',
    `content`     mediumtext           NOT NULL COMMENT '消息正文',
    `ext`         varchar(2048)        NOT NULL DEFAULT '' COMMENT '扩展信息',
    `created_at`  datetime             NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`  datetime             NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    `is_deleted`  bigint(20)           NOT NULL DEFAULT '0' COMMENT '逻辑删除（0=未删除，删除时赋值为当前记录的主键id）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_message_id_is_deleted` (`message_id`, `is_deleted`),
    KEY `idx_session_id_seq_no_is_deleted` (`session_id`, `seq_no`, `is_deleted`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='Ai对话-消息记录关系表';

CREATE TABLE IF NOT EXISTS `obs_ai_message_relation`
(
    `id`         int(11) unsigned NOT NULL AUTO_INCREMENT,
    `session_id` bigint(20)       NOT NULL COMMENT '会话id',
    `title`      varchar(60)      DEFAULT '' COMMENT '对话标题',
    `created_by` varchar(60)      NOT NULL DEFAULT '' COMMENT '创建人',
    `created_at` datetime         NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_by` varchar(60)      NOT NULL DEFAULT '' COMMENT '更新人',
    `updated_at` datetime         DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted` bigint(20)       DEFAULT '0' COMMENT '逻辑删除（0=未删除，删除时赋值为当前记录的主键id）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_session_id` (`session_id`, `is_deleted`),
    KEY `ik_created_by` (`created_by`, `is_deleted`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='Ai对话-消息关联关系表';

CREATE TABLE IF NOT EXISTS `obs_ai_message_feedback`
(
    `id`               bigint(20)  NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `message_id`       varchar(64) NOT NULL COMMENT '消息唯一ID(对应obs_ai_message_record.message_id,MyBatis-Plus IdWorker雪花ID)',
    `session_id`       bigint(20)  NOT NULL COMMENT '会话ID(对应obs_ai_message_record.session_id,便于按会话聚合统计)',
    `feedback_type`    varchar(16) NOT NULL COMMENT '反馈类型: LIKE-点赞 / DISLIKE-点踩',
    `feedback_content` text        DEFAULT NULL COMMENT '用户返回的反馈文本(可选)',
    `feedback_user`    varchar(64) NOT NULL COMMENT '反馈用户标识(用户名)',
    `created_at`       datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       datetime    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`       bigint(20)  NOT NULL DEFAULT '0' COMMENT '逻辑删除(0=未删除,删除时赋值为记录主键ID)',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_message_user` (`message_id`, `feedback_user`) COMMENT '唯一约束:同一用户对同一消息仅一条反馈',
    KEY `idx_session` (`session_id`) COMMENT '索引:按会话维度统计',
    KEY `idx_feedback_type` (`feedback_type`) COMMENT '索引:按反馈类型统计点赞率',
    KEY `idx_created_at` (`created_at`) COMMENT '索引:按时间趋势统计'
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='Agent对话回答反馈记录';

-- 默认开启故障自动根因诊断触发规则（幂等初始化，避免空规则表导致 NO_RULE_MATCH 静默丢弃告警）
INSERT IGNORE INTO `obs_ai_diagnosis_rule`
    (`id`, `policy_type`, `name`, `enabled`, `priority`, `conditions`, `action`, `description`)
VALUES
    (1, 'TRIGGER_RULE', 'default-auto-diagnosis', 1, 1000, NULL, 'proceed', '默认开启故障自动根因诊断');
