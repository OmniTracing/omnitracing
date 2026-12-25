create table `t_paas_app_key`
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
    `deleted`       bigint  not null default 0 comment '删除状态,0未删除,其他删除',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas应用密钥表';


create table `t_paas_instance`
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
    `deleted`       bigint  not null default 0 comment '删除状态,0未删除,其他删除',
    KEY `idx_index_name` (`instance_id`, `deleted`),
    UNIQUE KEY `uk` (`group_id`, `type`, `instance_id`, `env`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas实例表';


create table `t_paas_metric`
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
    `deleted`       bigint  not null default 0 comment '删除状态,0未删除,其他删除',
    UNIQUE KEY `uk` (`usage_type`,`paas_type`, `namespace`,`metric_name`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment 'paas指标表';


create table `t_service_paas_instance_relation`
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
    `deleted`       bigint  not null default 0 comment '删除状态,0未删除,其他删除',
    UNIQUE KEY `uk` (`group_id`, `service_name`, `instance_id`, `env`, `deleted`),
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 comment '服务跟paas实例关联表';


insert into t_paas_metric(usage_type, paas_type, namespace, metric_name, metric_cname, unit, period, stat_type, status, category, create_by, update_by, create_at, update_at)
select usage_type, paas_type, namespace, metric_name, metric_cname, unit, period, stat_type, status, category, create_by, update_by, create_at, update_at from paas_metric where deleted = 'n';

insert into t_paas_app_key (group_id, name, secret_id, secret_key)
select group_id, name, secret_id, secret_key from paas_app_key where deleted = 'n';

insert into t_service_paas_instance_relation(group_id, service_name, instance_id, env, create_by, update_by, create_at, update_at)
select group_id, service_name, instance_id, env, create_by, update_by, create_at, update_at from service_paas_instance_relation where deleted = 'n';

insert into t_paas_instance(group_id, name, instance_id, region, ip, port, type, env)
select group_id, name, instance_id, region, ip, port, type, env from paas_instance where deleted = 'n';
