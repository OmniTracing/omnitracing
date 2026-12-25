create table alert_metric_alias
(
    `id`         bigint unsigned not null AUTO_INCREMENT comment 'id',
    `name`       varchar(100) null comment '名称',
    `category`   varchar(20)  default null comment '类别，Dubbo主调、被调',
    `express`    text default null comment '对应的prome 表达式模板',
    `unit`       varchar(64)  default null comment '单位, %, ms',
    `show_time_range`  tinyint(1) DEFAULT 1 comment '是否显示时间范围, 1、显示，0、不显示',
    `create_by`  varchar(64)     not null default '' comment '创建人',
    `update_by`  varchar(64)     not null default '' comment '更新人',
    `create_at`  timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`  timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment '告警指标别名映射';


alter table `alert_metric_alias`  add `show_time_range` tinyint(1) DEFAULT 1 comment '是否显示时间范围, 1、显示，0、不显示';



create table alert_metric_category
(
    `id`         bigint unsigned not null AUTO_INCREMENT comment 'id',
    `name`       varchar(100) null comment '名称',
    `category`   varchar(20)  default null comment '类别，Dubbo主调、被调',
    `create_by`  varchar(64)     not null default '' comment '创建人',
    `update_by`  varchar(64)     not null default '' comment '更新人',
    `create_at`  timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`  timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    UNIQUE KEY `uk` (`category`, `deleted`) COMMENT '唯一索引',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment '告警指标分类';


create table alert_metric_template
(
    `id`                bigint unsigned not null AUTO_INCREMENT comment 'id',
    `name`              varchar(100) default null comment '名称',
    `description`       varchar(100) default null comment '描述',
    `icon`              varchar(256) default null comment '图片',
    `category`          varchar(20)  default null comment '监控项，Dubbo主调、被调',
    `metric_select`     text default null comment '指标条件',
    `metric_filter`     text default null comment '指标筛选条件',
    `metric_group`      varchar(100) default null comment '指标分组',
    `create_by`         varchar(64)     not null default '' comment '创建人',
    `update_by`         varchar(64)     not null default '' comment '更新人',
    `create_at`         timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`         timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`           char(1) not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) comment '告警规则模板';



create table alert_metric_label_alias
(
    `id`                bigint unsigned not null AUTO_INCREMENT comment 'id',
    `name`              varchar(100) default null comment '名称',
    `label`             varchar(100) default null comment '标签',
    `category`          varchar(20)  default null comment '监控项，Dubbo主调、被调',
    `create_by`         varchar(64)     not null default '' comment '创建人',
    `update_by`         varchar(64)     not null default '' comment '更新人',
    `create_at`         timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`         timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`           char(1) not null default 'n' comment '删除标志,n、y',
    UNIQUE KEY `uk` (`category`, `label`, `deleted`) COMMENT '唯一索引',
    PRIMARY KEY (id)
) comment '指标标签别名表';


alter table `alert_rule` add `source` varchar(20) NOT NULL DEFAULT '' COMMENT '类型,自定义告警规则, 通过模板创建规则';
alter table `alert_rule` add `prom_ql_builder` text DEFAULT NULL COMMENT 'QL图形操作页面数据';
alter table `alert_rule` add `enable_dispatch_strategy` tinyint(1) DEFAULT 1 COMMENT '是否启用分派策略';

alter table `alert_his_event` add `enable_dispatch_strategy` tinyint(1) DEFAULT 1 COMMENT '是否启用分派策略';
alter table `alert_cur_event` add `enable_dispatch_strategy` tinyint(1) DEFAULT 1 COMMENT '是否启用分派策略';

alter table `alert_his_event` add `notify_users` varchar(255) NOT NULL DEFAULT '' COMMENT '通知人,空格分割';

alter table `alert_cur_event` add `notify_users` varchar(255) NOT NULL DEFAULT '' COMMENT '通知人,空格分割';

