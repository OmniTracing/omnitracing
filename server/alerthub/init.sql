
## 不要 drop database, 这里只是 n9e_v6 的一部分
use n9e_v6;

drop table if exists hub_group_integration;
drop table if exists hub_his_incidents;
drop table if exists hub_his_alerts;
drop table if exists hub_operate_audit;
drop table if exists hub_his_alert_events;
drop table if exists hub_alert_group_rule;
drop table if exists hub_alert_flapping_rule;
drop table if exists hub_alert_silence_rule;
drop table if exists hub_alert_silence_rule_period;
drop table if exists hub_alert_inhibit_rule;

# 业务组专属集成表, 分配integration key
CREATE TABLE hub_group_integration
(
    id               bigint unsigned not null auto_increment,
    datasource_type  varchar(32)     not null default '' comment 'prometheus, zabbix, grafana, tencent_cms',
    group_id         bigint          not null,
    integration_name varchar(255)    not null default '',
    integration_key  varchar(64)     not null default '告警集成 key',
    create_by        varchar(64)     not null default '',
    create_at        timestamp                default CURRENT_TIMESTAMP null,
    update_by        varchar(64)     not null default '',
    update_at        timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted          char(1)         not null default 'n',
    PRIMARY KEY (id),
    UNIQUE KEY (integration_key)
) ENGINE = InnoDB AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 故障表
CREATE TABLE hub_his_incidents
(
    id             bigint unsigned not null AUTO_INCREMENT,
    incident_id    varchar(32)     not null comment '故障 uuid',
    group_id       bigint unsigned not null comment 'biz group id',
    group_name     varchar(255)    not null default '' comment 'busi group name',
    datasource_id  bigint          not null default 0 comment 'alert integration datasource id, 0: n9e',
    title          varchar(1000)   not null default '' comment 'incident title',
    description    text comment '',
    hash           varchar(64)     not null comment 'fingerprint, hash(rule_id + group_id + ioaid + labels)', # 同第一条告警的告警指纹
    severity       tinyint(1)      not null comment '严重程度 1:Critical 2:Warning 3:Info',
    status         tinyint(1)      not null comment '状态 1:Critical 2:Warning 3:Info, 0: Ok',
    root_cause     varchar(1000)   not null default '' comment '故障原因',
    impact         varchar(1000)   not null default '' comment '影响范围',
    resolution     text comment '故障解决办法',
    progress       varchar(64)     not null default '' comment '处理进度 triggered, processing, closed',
    start_time     bigint          not null default 0 comment '故障触发时间, 秒时间戳',
    last_time      bigint          not null default 0 comment '最新告警时间, 关联告警中最新事件推送时间, 秒时间戳, 默认为 0',
    recover_time   bigint          not null default 0 comment '故障恢复时间, 关联的告警全部恢复时, 故障也会自动恢复, 秒时间戳, 默认为 0',
    ack_time       bigint          not null default 0 comment '首次被认领时间, 故障可以被多人认领, 此时间为最早的认领时间, 秒时间戳, 默认为 0',
    close_time     bigint          not null default 0 comment '',
    alert_cnt      bigint          not null default 0 comment '累计聚合告警数量',
    aggr_mode      char(1)         not null default 'n' comment '聚合模式 n: 不聚合 r: 规则聚合 i: 智能聚合',
    snoozed_before bigint          not null default 0 comment '屏蔽截止时间, 秒时间戳',
    labels         varchar(2048)   not null default '' comment 'json obj',
    creator_id     varchar(64)     not null default '' comment '故障创建人员信息，仅手动创建故障时存在',
    closer_id      varchar(64)     not null default '' comment '故障关闭人员信息，仅手动关闭故障时存在',
    detail_url     varchar(255)    not null default '' comment '故障详情 url',
    event_metric_info_json text default '' comment '告警事件指标信息',
    event_begin_time bigint default null comment '告警时间开始时间(第一次探测到故障的时间点，即触发时间-持续时间）',
    create_by   varchar(64)     not null default '',
    create_at   timestamp                default CURRENT_TIMESTAMP null,
    update_by   varchar(64)     not null default '',
    update_at   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted        char(1)         not null default 'n',
    PRIMARY KEY (id),
    UNIQUE KEY (group_id, incident_id),
    KEY (hash)
) ENGINE = InnoDB AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# TODO 指派记录 incident_assigned_to

# 认领记录
CREATE TABLE hub_his_incident_responders
(
    id           bigint unsigned not null AUTO_INCREMENT,
    incident_id  varchar(32)     not null comment '故障id',
    responder_id varchar(64)     not null comment '认领用户 id',
    assigned_at  bigint          not null default 0 comment '指派时间, 分派的时候是否会写这里?',
    ack_at       bigint          not null default 0 comment '认领时间, 秒时间戳, 默认为 0',
    close_at     bigint(20)      not NULL DEFAULT 0 COMMENT '关闭时间，秒时间戳，默认为0',
    create_by    varchar(64)     not null default '',
    create_at    timestamp                default CURRENT_TIMESTAMP null,
    update_by    varchar(64)     not null default '',
    update_at    timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted      char(1)         not null default 'n',
    PRIMARY KEY (id),
    KEY (incident_id)
) ENGINE = InnoDB AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 操作记录表
CREATE TABLE hub_operate_audit
(
    id         bigint unsigned not null AUTO_INCREMENT,
    creator_id varchar(64)     not null default '' comment '操作人员 id',
    account_id varchar(64)     not null default '' comment '关联人员 id',
    ref_id     varchar(32)     not null default '' comment '关联资源 id',
    type       varchar(32)     not null default '' comment '操作类型 (通知: i_notify)',
    detail     json            not null comment '操作详情, 不同的类型对应的结构不同',
    create_at   timestamp      default CURRENT_TIMESTAMP null comment '创建时间',
    update_at   timestamp      default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    update_by   varchar(64)    not null default '' comment '更新人',
    deleted    char(1)         not null default 'n' comment '删除标志',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment '操作记录表';


# TODO 通知表
# TODO 故障关联变更事件
# TODO 故障合并表 (先不做合并 ?)

# 告警历史, 全量存储  需要滚动
CREATE TABLE hub_his_alerts
(
    id                bigint unsigned not null AUTO_INCREMENT,
    alert_id          varchar(32)     not null comment '告警 uuid',
    group_id          bigint unsigned not null comment 'biz group id',
    group_name        varchar(255)    not null default '' comment 'busi group name',
    datasource_id     bigint          not null default 0 comment 'alert integration datasource id, 0: n9e',
    datasource_ref_id varchar(255)    comment '告警关联凭证, rule_id or something from datasource',
    title             varchar(1000)   not null default '' comment 'alert title',
    description       text comment '',
    hash              varchar(64)     not null comment 'fingerprint, hash(rule_id + group_id + ioaid + labels)',
    incident_id       varchar(32)     comment '关联故障 id',
    severity          tinyint(1)      not null comment '严重程度 1:Critical 2:Warning 3:Info',
    status            tinyint(1)      not null comment '告警状态 1:Critical 2:Warning 3:Info, 0: Ok',
    responder_id      varchar(64)     comment 'ioa id',
    progress          varchar(64)     not null default 'triggered' comment '处理进度 triggered, processing, closed',
    is_recovered      tinyint(1)      not null default 0 comment '0:triggering 1:recovered',
    start_time        bigint          not null default 0 comment '告警可能频繁触发和恢复, 这为首次触发时间（平台接收到的首个事件的时间, 秒时间戳',
    recover_time      bigint          not null default 0 comment '告警恢复时间（平台上一次接收到结束类型事件的时间, 秒时间戳)，默认为 0, 告警恢复时同时会更新close_time',
    last_time         bigint          not null default 0 comment '最新事件时间 (平台接收到的最新事件时间, 秒时间戳), 仅当合入新告警事件时更新',
    close_time        bigint          not null default 0 comment '关闭时间，这个是处理进度的关闭，不代表告警真的恢复. 秒时间戳，默认为 0',
    event_cnt         bigint          not null default 0 comment '累计聚合事件数量',
    labels            varchar(2048)   comment 'json obj',
    trigger_value     varchar(255) comment '触发值',
    event_metric_info_json text default '' comment '告警事件指标信息',
    event_begin_time bigint default null comment '告警时间开始时间(第一次探测到故障的时间点，即触发时间-持续时间）',
    create_by   varchar(64)     not null default '',
    create_at   timestamp                default CURRENT_TIMESTAMP null,
    update_by   varchar(64)     not null default '',
    update_at   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted           char(1)         not null default 'n',
    PRIMARY KEY (id),
    UNIQUE KEY (group_id, alert_id),
    KEY (hash)
) ENGINE = InnoDB AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 告警事件表 (日志正文告警通知也存在这个表) TODO 考虑是否分表, 还是滚动存储
CREATE TABLE hub_his_alert_events
(
    id            bigint unsigned not null AUTO_INCREMENT,
    group_id      bigint unsigned not null comment 'biz group id',
    datasource_id bigint          not null default 0 comment 'alert integration datasource id, 0: n9e',
    datasource_type varchar(50)   default  null comment '数据类型',
    title         varchar(1000)   not null default '' comment 'event title',
    description   text comment '',
    alert_id      varchar(50)     not null comment '关联告警 id',
    hash          varchar(64)     not null comment 'fingerprint, hash(rule_id + group_id + ioaid + labels)',
    status        tinyint(1)      not null comment '状态 1:Critical 2:Warning 3:Info, 0: Ok',
    severity      tinyint(1)      not null comment '严重程度 1:Critical 2:Warning 3:Info',
    event_time    bigint          not null default 0 comment '事件时间, 秒时间戳',
    labels        varchar(2048)   comment 'kv values, split by ,',
    create_by   varchar(64)     not null default '',
    create_at   timestamp                default CURRENT_TIMESTAMP null,
    update_by   varchar(64)     not null default '',
    update_at   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    PRIMARY KEY (id),
    KEY `idx_alert_id` (`alert_id`),
    KEY (hash)
) ENGINE = InnoDB AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 告警聚合配置表 (group_id 维度唯一)
CREATE TABLE hub_alert_group_rule
(
    id              bigint unsigned not null auto_increment,
    group_id        bigint          not null comment '所属业务组 id',
    mode            char(1)         not null default 'n' comment '聚合模式 n: 不聚合 r: 规则聚合 i: 智能聚合',
    equals          varchar(255)    not null default '' comment '聚合属性, 二维数组 attr1, attr2, labels.key1 | labels.key1, labels.key2 | attr3, labels.key3 (属性枚举: title/description/severity)',
    time_window     bigint          not null default 0 comment '聚合窗口 (min), 0 表示不聚合',
    storm_threshold bigint          not null default 0 comment '风暴预警 (告警次数), 0 表示不开启',
    create_by       varchar(64)     not null default '',
    create_at       timestamp                default CURRENT_TIMESTAMP null,
    update_by       varchar(64)     not null default '',
    update_at       timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted         char(1)         not null default 'n',
    PRIMARY KEY (id),
    UNIQUE KEY (group_id)
) ENGINE = Innodb AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 告警收敛配置 (group_id 维度唯一)
CREATE TABLE hub_alert_flapping_rule
(
    id          bigint unsigned not null auto_increment,
    group_id    bigint          not null comment '所属业务组 id',
    in_mins     bigint          not null default 15 comment '统计时间窗口，单位分钟, 范围[1,1440]',
    max_changes bigint          not null default 3 comment '时间窗口内相同故障最大发生次数, 范围[2,100], dedup_key相同时，认为故障相同',
    mute_mins   bigint          not null default 60 comment '静默时间窗口，单位分钟 范围[30,1440]',
    create_by   varchar(64)     not null default '',
    create_at   timestamp                default CURRENT_TIMESTAMP null,
    update_by   varchar(64)     not null default '',
    update_at   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted     char(1)         not null default 'n',
    PRIMARY KEY (id),
    KEY (group_id)
) ENGINE = Innodb AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 静默规则
CREATE TABLE hub_alert_silence_rule
(
    id          bigint unsigned not null auto_increment,
    group_id    bigint          not null comment '所属业务组 id',
    rule_name   varchar(255)    not null default '' comment '规则名称',
    description varchar(255)    not null default '' comment '规则描述',
    filters     text            not null comment '过滤条件, 至少有一条规则, json 格式 [[{}, {}], [...]]',
    start_time  bigint          not null default 0 comment '单次静默: 告警时间过滤开始时间, 秒时间戳',
    end_time    bigint          not null default 0 comment '单次静默: 告警时间过滤结束时间, 秒时间戳',
    status      tinyint(1)      not null default 1 comment '规则状态 1: 启用 0: 禁用',
    priority    int(4)          not null default 0 comment '生效优先级, 越小越靠前 [0-9999]',
    create_by   varchar(64)     not null default '',
    create_at   timestamp                default CURRENT_TIMESTAMP null,
    update_by   varchar(64)     not null default '',
    update_at   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted     char(1)         not null default 'n',
    PRIMARY KEY (id),
    KEY (group_id)
) ENGINE = Innodb AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 周期静默时段
CREATE TABLE hub_alert_silence_rule_period
(
    id             bigint unsigned not null auto_increment,
    time_filter_id bigint          not null comment '静默规则 id',
    repeat_weekday varchar(32)     not null default '' comment '重复星期1, 2, 3, 4, 5, 6, 7',
    start          varchar(8)      not null default '' comment '重复开始时间, 分钟粒度, 00:00',
    end            varchar(8)      not null default '' comment '重复结束时间, 分钟粒度, 23:59',
    create_by      varchar(64)     not null default '',
    create_at      timestamp                default CURRENT_TIMESTAMP null,
    update_by      varchar(64)     not null default '',
    update_at      timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted        char(1)         not null default 'n',
    PRIMARY KEY (id),
    KEY (time_filter_id)
) ENGINE = Innodb AUTO_INCREMENT=1
  DEFAULT CHARSET = utf8mb4;

# 告警抑制策略
CREATE TABLE hub_alert_inhibit_rule
(
    id            bigint unsigned not null auto_increment,
    group_id      bigint          not null comment '所属业务组 id',
    rule_name     varchar(255)    not null default '' comment '规则名称',
    description   varchar(255)    not null default '' comment '规则描述',
    status        int(2)          not null default 1 comment '启用:1/禁用:0',
    source_filter text            not null comment '源告警过滤条件, 至少有一条规则, json 格式 [[{}, {}], [...]]',
    target_filter text            not null comment '目标告警过滤条件, 至少有一条规则, json 格式 [[{}, {}], [...]]',
    equals        varchar(255)    not null default '' comment '聚合属性, 二维数组 attr1, attr2, labels.key1 | labels.key1, labels.key2 | attr3, labels.key3 (属性枚举: title/description/severity)',
    create_by     varchar(64)     not null default '',
    create_at     timestamp                default CURRENT_TIMESTAMP null,
    update_by     varchar(64)     not null default '',
    update_at     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    deleted       char(1)         not null default 'n',
    PRIMARY KEY (id),
    KEY (group_id)
) ENGINE = Innodb AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4;

CREATE TABLE `hub_alert_event` (
    `id` bigint unsigned not null comment 'use alert_his_event.id',
    `cate` varchar(128) not null,
    `datasource_id` bigint not null default 0 comment 'datasource id',
    `cluster` varchar(128) not null,
    `group_id` bigint unsigned not null comment 'busi group id of rule',
    `group_name` varchar(255) not null default '' comment 'busi group name',
    `hash` varchar(64) not null comment 'rule_id + vector_pk',
    `rule_id` bigint unsigned not null,
    `rule_name` varchar(255) not null,
    `rule_note` varchar(2048) not null default 'alert rule note',
    `rule_prod` varchar(255) not null default '',
    `rule_algo` varchar(255) not null default '',
    `severity` tinyint(1) not null comment '0:Emergency 1:Warning 2:Notice',
    `prom_for_duration` int not null comment 'prometheus for, unit:s',
    `prom_ql` varchar(8192) not null comment 'promql',
    `prom_eval_interval` int not null comment 'evaluate interval',
    `callbacks` varchar(255) not null default '' comment 'split by space: http://a.com/api/x http://a.com/api/y',
    `runbook_url` varchar(255),
    `notify_recovered` tinyint(1) not null comment 'whether notify when recovery',
    `notify_channels` varchar(255) not null default '' comment 'split by space: sms voice email dingtalk wecom',
    `notify_groups` varchar(255) not null default '' comment 'split by space: 233 43',
    `notify_repeat_next` bigint not null default 0 comment 'next timestamp to notify, get repeat settings from rule',
    `notify_cur_number` int not null default 0 comment '',
    `target_ident` varchar(191) not null default '' comment 'target ident, also in tags',
    `target_note` varchar(191) not null default '' comment 'target note',
    `first_trigger_time` bigint,
    `trigger_time` bigint not null,
    `trigger_value` varchar(255) not null,
    `annotations` text not null comment 'annotations',
    `rule_config` text not null comment 'annotations',
    `tags` varchar(1024) not null default '' comment 'merge data_tags rule_tags, split by ,,',
    PRIMARY KEY (`id`),
    KEY (`hash`),
    KEY (`rule_id`),
    KEY (`trigger_time`, `group_id`),
    KEY (`notify_repeat_next`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4;

CREATE TABLE `hub_alert_strategy_config` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `group_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '组别id',
  `strategy_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '策略id',
  `template_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '模版id',
  `strategy_name` varchar(200) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '策略名称',
  `strategy_remark` varchar(500) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '策略描述',
  `strategy_script` varchar(3000) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '策略脚本',
  `status` tinyint(1) NOT NULL DEFAULT '1' COMMENT '状态（0已删除，1待发布， 2生效中）',
  `order_no` int(6) unsigned NOT NULL COMMENT '策略执行顺序',
  `ext_json` text CHARACTER SET utf8 COMMENT '创建参数',
  `deleted` varchar(2) CHARACTER SET utf8 NOT NULL DEFAULT 'n' COMMENT '是否删除',
  `create_by` varchar(35) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '创建人',
  `create_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(35) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '更新人',
  `update_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_strategy_id` (`strategy_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='告警策略表';

 CREATE TABLE `hub_alert_template` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `status` tinyint(1) unsigned NOT NULL DEFAULT '1' COMMENT '状态（0已删除，1待发布， 2生效中）',
  `group_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '组别id',
  `template_name` varchar(64) NOT NULL DEFAULT '' COMMENT '模版名称',
  `transform_rule` varchar(3000) NOT NULL DEFAULT '' COMMENT '格式转换脚本',
  `deleted` varchar(2) NOT NULL DEFAULT 'n' COMMENT '是否删除',
  `create_by` varchar(60) NOT NULL DEFAULT '' COMMENT '创建人',
  `create_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(60) NOT NULL DEFAULT '' COMMENT '更新人',
  `update_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_group_id` (`group_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='告警模版表';

CREATE TABLE `hub_alert_strategy_notify_user_relation` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `strategy_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '策略id',
  `user_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '用户id',
  `level` int(6) NOT NULL DEFAULT '0' COMMENT '告警等级',
  `alert_channel` tinyint(1) unsigned NOT NULL DEFAULT '0' COMMENT '告警渠道',
  `handle_time_limit` int(6) NOT NULL DEFAULT '0' COMMENT '故障处理超时时间',
  `deleted` varchar(2) CHARACTER SET utf8 NOT NULL DEFAULT 'n',
  `dispatcher_type` tinyint(1) not null default 1 comment '分派类型，1手动，2智能',
  `alert_upgrade_type` tinyint(1) NOT NULL DEFAULT '0' COMMENT '告警升级类型',
  `create_by` varchar(35) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '创建人',
  `create_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_by` varchar(35) CHARACTER SET utf8 NOT NULL DEFAULT '' COMMENT '更新人',
  `update_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  KEY `idx_strategy_id` (`strategy_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='告警策略通知关联表';

CREATE TABLE `hub_alert_dispatch_relation` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT,
  `service_name` varchar(150) NOT NULL DEFAULT '' COMMENT '服务名称',
  `http_url` varchar(300) NOT NULL DEFAULT '' COMMENT 'http接口地址',
  `dubbo_api` varchar(300) NOT NULL DEFAULT '' COMMENT 'dubbo接口地址',
  `ip` varchar(30) NOT NULL DEFAULT '' COMMENT '机器ip地址',
  `user_id` int(11) unsigned NOT NULL DEFAULT '0' COMMENT '用户id',
  `group_id` int(3) NOT NULL DEFAULT '0' COMMENT '组别id',
  `deleted` varchar(1) NOT NULL DEFAULT 'n' COMMENT '删除状态',
  `create_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_by` varchar(11) NOT NULL DEFAULT '' COMMENT '创建人',
  `update_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by` varchar(11) NOT NULL DEFAULT '' COMMENT '更新人',
  PRIMARY KEY (`id`),
  KEY `idx_service_name` (`service_name`),
  KEY `idx_http_url` (`http_url`),
  KEY `idx_dubbo_api` (`dubbo_api`),
  KEY `idx_ip` (`ip`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8mb4 COMMENT='智能分派关联表';

alter table user_group add qywx_group_id int(11) not null default 0 comment '企业微信组织架构下的组别id' after note;
ALTER TABLE hub_his_alert_events ADD INDEX idx_group_id_create_at_deleted(group_id,create_at,deleted);

alter table hub_alert_silence_rule add mode int(3) not null default 0 comment '静默模式, 0: 单次静默, 1: 周期静默' after filters;

alter table hub_alert_template add remark varchar(200) not null default '' comment '备注' after transform_rule;

CREATE TABLE `hub_alert_template_biz_group` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT COMMENT '主键id',
  `template_id` int(11) DEFAULT NULL COMMENT '模版id',
  `biz_group_id` int(11) DEFAULT NULL COMMENT '业务组id',
  `deleted` varchar(1) NOT NULL DEFAULT 'n',
  `create_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_by` varchar(35) DEFAULT NULL COMMENT '创建人',
  `update_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近更新时间',
  `update_by` varchar(35) DEFAULT NULL COMMENT '最近更新人',
  PRIMARY KEY (`id`),
  KEY `idx_template_id_group_id` (`template_id`,`biz_group_id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8 COMMENT='告警模版业务组关联表';

insert into hub_alert_template_biz_group (template_id,biz_group_id) values (1,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (3,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (4,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (5,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (6,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (7,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (8,3);
insert into hub_alert_template_biz_group (template_id,biz_group_id) values (9,3);

CREATE TABLE `hub_subscribe_resource` (
  `id` int(11) unsigned NOT NULL AUTO_INCREMENT,
  `resource_name` varchar(300) DEFAULT '' COMMENT '资源名称',
  `resource_type` varchar(60) DEFAULT '' COMMENT '资源类型',
  `user_id` bigint(20) unsigned DEFAULT '0' COMMENT '用户id',
  `deleted` varchar(1) NOT NULL DEFAULT 'n' COMMENT '是否删除（y,n）',
  `create_at` datetime DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `create_by` varchar(20) DEFAULT '' COMMENT '创建人',
  `update_at` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `update_by` varchar(20) DEFAULT '' COMMENT '最近更新人',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET=utf8 COMMENT='资源订阅表';

