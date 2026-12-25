package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.BizGroupPO;

/**
 * 业务组相关
 * @create 2024/4/1 10:56
 */
public interface BizGroupService {

    /**
     * 通过业务名字查询
     * @param name
     * @return
     */
    BizGroupPO getByGroupName(String name);

    /**
     * 根据项目id查询
     *
     * @param projectId
     * @return
     */
    BizGroupPO getByProjectId(Integer projectId);
}
