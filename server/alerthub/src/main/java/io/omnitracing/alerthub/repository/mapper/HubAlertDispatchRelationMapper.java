package io.omnitracing.alerthub.repository.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import io.omnitracing.alerthub.repository.domain.HubAlertDispatchRelationPO;

import java.util.List;

/**
 * @create 2024/2/20 20:08
 * @description
 */
public interface HubAlertDispatchRelationMapper extends BaseMapper<HubAlertDispatchRelationPO> {

    /**
     * 查询具体负责人
     *
     * @param hubAlertDispatchRelationPO
     * @return
     */
    List<HubAlertDispatchRelationPO> queryRelations(HubAlertDispatchRelationPO hubAlertDispatchRelationPO);
}
