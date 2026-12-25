CREATE TABLE hub_duty_schedule
(
    `id`            bigint unsigned not null AUTO_INCREMENT comment 'id',
    `group_id`      int             not null  comment '业务组ID',
    `name`          varchar(100)    default null comment '名称',
    `status`        varchar(20)    not null default '' comment '状态',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `create_at`     timestamp                default CURRENT_TIMESTAMP null comment '创建时间',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `update_at`     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`       char(1)         not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 COMMENT='值班配置表';


CREATE TABLE hub_duty_schedule_rule
(
    `id`            bigint unsigned not null AUTO_INCREMENT comment 'id',
    `schedule_id`   int             not null  comment '值班ID',
    `group_id`      int             not null  comment '业务组ID',
    `name`          varchar(100)    default  null comment '名称',
    `user_ids`      varchar(1024)   default  null comment '值班人员列表',
    `start_time`    datetime        default  null comment '开始时间',
    `end_time`      datetime        default  null comment '结束时间',
    `create_by`     varchar(64)     not null default '' comment '创建人',
    `create_at`     timestamp       default CURRENT_TIMESTAMP null comment '创建时间',
    `update_by`     varchar(64)     not null default '' comment '更新人',
    `update_at`     timestamp       default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    `deleted`       char(1)         not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 COMMENT='值班规则表';
