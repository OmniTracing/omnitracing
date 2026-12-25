package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.BizGroupPO;

import java.util.List;

/**
 * @create 2024/3/21 16:52
 * @description
 */
public interface BusiGroupService {


    List<BizGroupPO> queryAll();

    /**
     * 批量查询
     *
     * @param idList
     * @return
     */
    List<BizGroupPO> queryInIds(List<Long> idList);

    /**
     * 根据用户名查询所在的业务组
     *
     * @param username
     * @return
     */
    List<BizGroupPO> queryByUsername(String username);
}
