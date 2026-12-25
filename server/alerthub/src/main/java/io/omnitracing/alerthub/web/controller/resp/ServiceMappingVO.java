package io.omnitracing.alerthub.web.controller.resp;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Objects;

/**
 * @create 2025/3/3 16:57
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ServiceMappingVO {

    /**
     * 关联组ID
     */
    private Long groupId;

    /**
     * 服务名
     */
    private String service;

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        ServiceMappingVO that = (ServiceMappingVO) o;
        return Objects.equals(groupId, that.groupId) && Objects.equals(service, that.service);
    }

    @Override
    public int hashCode() {
        return Objects.hash(groupId, service);
    }

}
