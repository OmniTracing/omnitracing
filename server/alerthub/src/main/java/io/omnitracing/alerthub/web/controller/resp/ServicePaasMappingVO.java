package io.omnitracing.alerthub.web.controller.resp;

import io.omnitracing.alerthub.client.datacollector.enums.PaasTypeEnum;
import lombok.Data;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * @create 2025/3/5 18:58
 */
@Data
@Accessors(chain = true)
public class ServicePaasMappingVO {

    /**
     * 服务名
     */
    private String service;

    /**
     * paas类型对应的实例列表
     */
    private List<PaasInstanceMappingVO> paasMap;


    @Data
    @Accessors(chain = true)
    public static class PaasInstanceMappingVO {

        /**
         * paas类型
         */
        private String type;

        /**
         * 名称
         */
        private String name;

        /**
         * 实例id列表
         */
        private Set<PaasInstanceInfo> instanceIdList;
    }

    @Data
    @Accessors(chain = true)
    public static class PaasInstanceInfo {

        /**
         * 名称
         */
        private String name;

        /**
         * 实例ID
         */
        private String instanceId;

        /**
         * 区域
         */
        private String region;

        /**
         * 可用区中文名
         */
        private String regionCname;

        /**
         * IP地址
         */
        private String ip;

        /**
         * 端口
         */
        private Integer port;

        /**
         * 类型，MySQL、Redis
         *
         * @see PaasTypeEnum#getCode()
         */
        private String type;

        /**
         * 环境类型，uat、prod
         */
        private String env;

        /**
         * 腾讯云地址
         * // TODO
         */
        private String tencentCloudUrl;

        /**
         * 服务列表
         */
        private List<String> serviceList;

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            PaasInstanceInfo that = (PaasInstanceInfo) o;
            return Objects.equals(instanceId, that.instanceId);
        }

        @Override
        public int hashCode() {
            return Objects.hashCode(instanceId);
        }
    }

    /**
     * 默认的paas映射列表
     * @return
     */
    public static List<ServicePaasMappingVO> getDefaultList() {
        List<ServicePaasMappingVO> list = new ArrayList<>();
        ServicePaasMappingVO vo = new ServicePaasMappingVO();
        list.add(vo);
        vo.setService("-");
        List<PaasInstanceMappingVO> mappingList = new ArrayList<>();
        vo.setPaasMap(mappingList);
        for (PaasTypeEnum value : PaasTypeEnum.values()) {
            mappingList.add(new PaasInstanceMappingVO()
                    .setType(value.getCode())
                    .setName(value.getName())
                    .setInstanceIdList(new HashSet<>()));
        }
        return list;
    }

}
