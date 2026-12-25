CREATE TABLE hub_alert_datasource
(
    id            bigint unsigned not null AUTO_INCREMENT,
    name varchar(50)   not  null comment '名字',
    type varchar(50)   not  null comment '类型',
    icon  varchar(512) default  null comment 'icon url',
    doc   text  default  null comment '说明文档',
    create_by     varchar(64)     not null default '' comment '创建人',
    create_at     timestamp                default CURRENT_TIMESTAMP null comment '创建时间',
    update_by     varchar(64)     not null default '' comment '更新人',
    update_at     timestamp                default CURRENT_TIMESTAMP on update CURRENT_TIMESTAMP null comment '更新时间',
    deleted       char(1)         not null default 'n' comment '删除标志,n、y',
    PRIMARY KEY (id)
) ENGINE = InnoDB AUTO_INCREMENT=1 DEFAULT CHARSET = utf8mb4 COMMENT='告警集成类型';

# 添加索引
create index index_ref_id_deleted  on hub_operate_audit (ref_id, deleted);
