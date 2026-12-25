/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.datacollector.enums;

import lombok.Getter;

import java.util.Arrays;

/**
 * Paas类型枚举
 * 实例对象的维度组合，格式为key-value键值对形式的集合。
 * 不同类型的实例字段完全不同，
 * 如CVM为[{"Name":"InstanceId","Value":"ins-j0hk02zo"}]，
 * Ckafka为[{"Name":"instanceId","Value":"ckafka-l49k54dd"}]，
 * COS为[{"Name":"appid","Value":"1258344699"},{"Name":"bucket","Value":"rig-1258344699"}]
 * @create 2024/12/20 10:54
 */
@Getter
public enum PaasTypeEnum {


    /**
     * CDB
     */
    CDB("CDB", "云数据库CDB", "InstanceId", "", ""),

    /**
     * TDSQL
     */
    TDSQL("TDSQL", "云数据库TDSQL", "InstanceId", "", ""),

    /**
     * REDIS
     */
    REDIS("REDIS", "云REDIS", "instanceid", "", ""),

    /**
     * Elasticsearch
     */
    ES("ES", "Elasticsearch", "uInstanceId", "", ""),

    /**
     * ETCD
     */
    ETCD("ETCD", "云原生ETCD", "instance_id", "", ""),

    /**
     * CKAFKA
     */
    CKAFKA("CKAFKA", "消息队列CKafka", "instanceId", "", ""),

    /**
     * PostgreSQL
     */
    PGSQL("PGSQL", "云数据库PostgreSQL", "resourceId", "", ""),

    ;

    private String code;
    private String name;
    private String instanceName;

    /**
     * 腾讯云实例管理页面地址
     */
    private String cloudUrl;

    /**
     * 腾讯云监控页面地址
     */
    private String cloudMonitorUrl;

    PaasTypeEnum(String code, String name, String instanceName, String cloudUrl, String cloudMonitorUrl) {
        this.code = code;
        this.name = name;
        this.instanceName = instanceName;
        this.cloudUrl = cloudUrl;
        this.cloudMonitorUrl = cloudMonitorUrl;
    }

    public static PaasTypeEnum getByCode(String code) {
        return Arrays.stream(PaasTypeEnum.values()).filter(t -> t.code.equals(code)).findAny().orElse(null);
    }

    /**
     * 获取腾讯云监控页面地址
     * @param typeEnum
     * @param instanceId
     * @param region
     * @param regionId
     * @return
     */
    public static String getCloudMonitorUrl(PaasTypeEnum typeEnum, String instanceId, String region, Integer regionId) {
        if (typeEnum == null) {
            return null;
        }
        switch (typeEnum) {
            case REDIS:
                if (regionId != null) {
                    return String.format(REDIS.getCloudMonitorUrl(), instanceId, regionId);
                }
                return REDIS.getCloudUrl();
            case CDB:
                if (regionId != null) {
                    return String.format(CDB.getCloudMonitorUrl(), String.format("%s-%s", regionId, instanceId));
                }
                return CDB.getCloudUrl();
            case TDSQL:
                return TDSQL.getCloudUrl();
            case ES:
                if (region!=null&&!region.isEmpty()){
                    return String.format(ES.getCloudMonitorUrl(), instanceId, region);
                }
                return String.format(ES.getCloudUrl(), instanceId, region);
            case ETCD:
                return ETCD.getCloudUrl();
            case CKAFKA:
                return CKAFKA.getCloudUrl();
            case PGSQL:
                return PGSQL.getCloudUrl();
            default:
                return null;
        }
    }

}
