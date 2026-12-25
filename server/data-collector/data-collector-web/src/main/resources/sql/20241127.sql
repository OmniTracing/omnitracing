CREATE DATABASE `tcd_observation_datacollector`;

create table paas_app_key
(
    `id`         bigint unsigned not null AUTO_INCREMENT comment 'id',
    `group_id`      int             not null  comment '业务组ID',
    `name`          varchar(100)    default null comment '名称',
    `secret_id`     varchar(100)    not null comment '应用ID',
    `secret_key`    varchar(100)    not null comment '密钥',
    `status`        varchar(10)     default 'enabled' comment 'enabled:启用，disabled:禁用',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `create_at`     timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`     timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas应用密钥表';


create table paas_instance
(
    `id`         bigint unsigned not null AUTO_INCREMENT comment 'id',
    `group_id`      int             not null  comment '业务组ID',
    `name`          varchar(100)    default null comment '名称',
    `instance_id`   varchar(100)    not null comment '实例ID',
    `region`        varchar(100)    not null comment '区域',
    `ip`            varchar(20)     default null comment 'IP地址',
    `port`          int     default null comment '端口',
    `type`          varchar(20)     not null comment '类型，MySQL、Redis',
    `status`        varchar(10)     default 'enabled' comment 'enabled:启用，disabled:禁用',
    `env`           varchar(5)      not null comment '环境，uat、prod',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `create_at`     timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`     timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    KEY `idx_index_name` (`instance_id`, `deleted`),
    UNIQUE KEY `uk` (`group_id`, `type`, `instance_id`, `env`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas实例表';


create table paas_metric
(
    `id`            bigint unsigned not null AUTO_INCREMENT comment 'id',
    `usage_type`     varchar(20)    not null comment '指标使用类型，job拉取，调用拓扑图使用',
    `paas_type`     varchar(20)    not null comment 'paas类型，自定义的，Mysql、Redis',
    `namespace`     varchar(50)    not null comment '命名空间，腾讯云定义的,如：QCE/CDB',
    `metric_name`   varchar(100)    not null comment '指标英文名',
    `metric_cname`  varchar(100)    default null comment '指标中文名',
    `unit`          varchar(20)    default null comment '单位',
    `period`        int    default null comment '统计周期，单位秒',
    `stat_type`     varchar(10)    not null comment '数据类型，sum、max、min、avg、last',
    `status`        varchar(10)     default 'enabled' comment 'enabled:启用，disabled:禁用',
    `category`      varchar(20)    default null comment '指标大类',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `create_at`     timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`     timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    UNIQUE KEY `uk` (`usage_type`,`paas_type`, `namespace`,`metric_name`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas指标表';


create table service_paas_instance_relation
(
    `id`         bigint unsigned not null AUTO_INCREMENT comment 'id',
    `group_id`      int             not null  comment '业务组ID',
    `service_name`  varchar(100)    not null comment '名称',
    `instance_id`   varchar(100)    not null comment '实例ID',
    `env`           varchar(5)      not null comment '环境，uat、prod',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `create_at`     timestamp         default CURRENT_TIMESTAMP null comment '创建时间',
    `update_at`     timestamp         default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`    char(1) not null default 'n' comment '删除标志,n、y',
    UNIQUE KEY `uk` (`group_id`, `service_name`, `instance_id`, `env`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment '服务跟paas实例关联表';
