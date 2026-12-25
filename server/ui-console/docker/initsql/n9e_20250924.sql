# 接入中心列表, 监控目标注册
ALTER TABLE `busi_group`
    ADD COLUMN `project_id` VARCHAR(64) NOT NULL DEFAULT '' COMMENT '绑定的项目ID' AFTER `name`;

CREATE TABLE `ob_targets`
(
    `id`            bigint unsigned not null auto_increment,
    `project_id`    bigint(11)     not null comment '项目ID',
    `biz_group_id`  bigint(20)      not null comment '原业务组ID, 临时关联字段, 后续会逐步迁移到 project_id',
    `target_id`     varchar(64)     not null comment '监控目标 ID, 针对不同的监控目标类型分别对应 前后端应用:app_id, 云组件:instant_id',
    `target_type`   varchar(32)     not null comment '目标类型: frontend / backend / flink /paas_component',
    `language`      varchar(24)     not null comment '目标语言: java / golang / python / nodejs / typescript / ruby / other',
    `alias`         varchar(128)             default '' comment '目标别名',
    `protocol`      varchar(32)     not null comment '上报协议: otel / prometheus / TAMv2',
    `ingest_method` varchar(32)     not null comment '指标摄入方式: pull / push',
    `ingest_status` tinyint(2)      not null default 0 comment '上报信号检测, 1: 正常 / 0: 中断',
    `probe_type`    varchar(24)     not null default '' comment '探针埋点方式: sdk / agent / sidecar',
    `create_by`     varchar(32)     not null default '',
    `create_at`     timestamp                default CURRENT_TIMESTAMP null,
    `update_by`     varchar(32)     not null default '',
    `update_at`     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`       char(1)         not null default 'n',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_target (target_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;


CREATE TABLE `ob_target_config`
(
    `id`            bigint unsigned not null auto_increment,
    `target_id`     varchar(64)     not null comment '监控目标 ID',
    `json_config`   text            not null comment '监控目标配置',
    `create_by`     varchar(32)     not null default '',
    `create_at`     timestamp                default CURRENT_TIMESTAMP null,
    `update_by`     varchar(32)     not null default '',
    `update_at`     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`       char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

# TODO 不同类型监控目标的 APM Tab 默认配置模版, 如前端 / 后端（Java / Go ）
CREATE TABLE `ob_target_apm_templates`
(
    `id`            bigint unsigned not null auto_increment,
    `template_name` varchar(32)     not null comment 'APM 模版名称',
    `target_type`   varchar(32)     not null comment '目标类型: frontend / backend',
    `language`      varchar(24)     not null comment '目标语言: java / golang / python / nodejs / typescript / ruby / other',
    `revision`      varchar(24)     not null comment '模版版本',
    `status`        int(3)          not null default '' comment '0 禁用 / 1 启用',

    `create_by`     varchar(32)     not null default '',
    `create_at`     timestamp                default CURRENT_TIMESTAMP null,
    `update_by`     varchar(32)     not null default '',
    `update_at`     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`       char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

# TODO 监控目标(应用)的 APM Tab 注册表
CREATE TABLE `ob_target_apm_tabs`
(
    `id`         bigint unsigned not null auto_increment,
    `project_id` bigint(11)    not null comment '项目ID',
    `target_id`  varchar(128)    not null default 0 comment '监控目标 ID, 服务类型对应 metadata-server中的 app_id',
    `tab_code`   varchar(64)     not null comment 'Tab Code: overview / app_topology / http_callee / http_caller / rpc_callee / rpc_caller / custom / thread_pool / kafka / db / jvm / host',
    `tab_name`   varchar(64)     not null comment '标签名: 总览（默认）/ 应用拓扑 / HTTP被调分析 / HTTP主调分析 / RPC被调分析 / RPC主调分析 / 自定义监控 / 线程池 / Kafka / DB / JVM / 主机(容器)',
    `status`     int(3)          not null default '' comment 'Tab 开关: 0 关闭 / 1 启用',
    `order`      int(3)          not null default '' comment 'Tab 排序',

    `create_by`  varchar(32)     not null default '',
    `create_at`  timestamp                default CURRENT_TIMESTAMP null,
    `update_by`  varchar(32)     not null default '',
    `update_at`  timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`    char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

# TODO 监控目标(应用)的 APM Tab 具体配置
CREATE TABLE `ob_target_apm_tab_config`
(
    `id`          bigint unsigned not null auto_increment,
    `project_id`  bigint(11)    not null comment '项目ID',
    `tab_id`      int(3)          not null default '' comment 'APM Tab ID',
    `json_config` text            not null default '' comment 'Tab Dashboard 配置',

    `create_by`   varchar(32)     not null default '',
    `create_at`   timestamp                default CURRENT_TIMESTAMP null,
    `update_by`   varchar(32)     not null default '',
    `update_at`   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`     char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE `ob_project_dashboard_dirs`
(
    `id`         bigint unsigned not null auto_increment,
    `project_id` bigint(11)     not null comment '项目ID',
    `dir_id`     varchar(256)    not null default '' comment 'Dashboard 目录',
    `dir_name`   varchar(256)    not null default '' comment 'Dashboard 目录',
    `order`      int(3)          not null default '' comment '顺序',
    `scope`      varchar(12)     not null default 'project' comment '视图范围: project / personal',
    `create_by`  varchar(32)     not null default '',
    `create_at`  timestamp                default CURRENT_TIMESTAMP null,
    `update_by`  varchar(32)     not null default '',
    `update_at`  timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`    char(1)         not null default 'n',
    PRIMARY KEY (`id`),
    UNIQUE KEY uk_project_dir (project_id, dir_id)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

CREATE TABLE `ob_project_dashboards`
(
    `id`             bigint unsigned not null auto_increment,
    `project_id`     bigint(11)     not null comment '项目ID',
    `dir_id`         varchar(256)    not null default '' comment '所属目录',
    `order`          int(3)          not null default '' comment '排序',
    `dashboard_name` varchar(64)     not null default 0 comment '监控目标 ID, 服务类型对应 metadata-server中的 app_id',
    # TODO 仪表盘, 配置要与前端组件约定好
    `json_config`    text            not null comment '仪表盘Json配置',
    `create_by`      varchar(32)     not null default '',
    `create_at`      timestamp                default CURRENT_TIMESTAMP null,
    `update_by`      varchar(32)     not null default '',
    `update_at`      timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`        char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

# Dashboard 内置 看板配置 （TODO 这里要看是否能够统一抽象 自定义指标图标看板配置 和标准Dashboard图表组件配置）
CREATE TABLE `ob_dashboard_panels`
(
    `id`          bigint unsigned not null auto_increment,
    `project_id`  bigint(11)    not null comment '项目ID',
    `json_config` text            not null comment '仪表盘Json配置',

    `create_by`   varchar(32)     not null default '',
    `create_at`   timestamp                default CURRENT_TIMESTAMP null,
    `update_by`   varchar(32)     not null default '',
    `update_at`   timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null,
    `deleted`     char(1)         not null default 'n',
    PRIMARY KEY (`id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4;

# TODO 指标库、 错误码重定义相关配置
