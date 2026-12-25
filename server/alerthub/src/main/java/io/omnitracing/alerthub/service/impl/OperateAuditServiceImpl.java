package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.repository.mapper.HubOperateAuditMapper;
import io.omnitracing.alerthub.service.OperateAuditService;
import io.omnitracing.alerthub.web.controller.req.OperateAuditReq;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.List;

/**
 * @create 2023/12/21 20:12
 */
@Service
public class OperateAuditServiceImpl extends ServiceImpl<HubOperateAuditMapper, HubOperateAuditPO> implements OperateAuditService {

    @Override
    public void insert(HubOperateAuditPO entity) {
        this.save(entity);
    }

    @Override
    public void batchInsert(List<HubOperateAuditPO> list) {
        this.batchInsert(list);
    }

    @Override
    public Page<HubOperateAuditPO> page(OperateAuditReq req) {
        return this.page(req.getPage(), req.queryWrappers());
    }

    @Override
    public HubOperateAuditPO queryLatestRecordByRefId(String refId, String type) {
        LambdaQueryWrapper<HubOperateAuditPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(HubOperateAuditPO::getRefId, refId);
        queryWrapper.eq(HubOperateAuditPO::getType, type);
        queryWrapper.eq(HubOperateAuditPO::getDeleted,"n");
        queryWrapper.last("limit 1");
        return this.getBaseMapper().selectOne(queryWrapper);
    }

    @Override
    public List<HubOperateAuditPO> queryInRefId(List<String> refIds) {
        LambdaQueryWrapper<HubOperateAuditPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.in(HubOperateAuditPO::getRefId, refIds);
        queryWrapper.eq(HubOperateAuditPO::getDeleted,"n");
        return this.list(queryWrapper);
    }

    @Override
    public List<HubOperateAuditPO> listBetweenId(Long minId, Long maxId, int size) {
        if (minId == null || maxId == null || minId >= maxId) {
            return Collections.emptyList();
        }
        LambdaQueryWrapper<HubOperateAuditPO> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.gt(HubOperateAuditPO::getId, minId)
                .le(HubOperateAuditPO::getId, maxId)
                .orderByAsc(HubOperateAuditPO::getId)
                .last("LIMIT " + size);
        return this.getBaseMapper().selectList(queryWrapper);
    }

    @Override
    public Long getMaxIdBeforeDayGap(int dayGap) {
        LocalDateTime thresholdTime = LocalDateTime.now().minusDays(dayGap);
        // 直接调用 Mapper 的 MAX(id) 方法，性能更优
        Long maxId = this.getBaseMapper().selectMaxIdByCreateAtBefore(
                Date.from(thresholdTime.atZone(ZoneId.systemDefault()).toInstant()));
        return maxId != null ? maxId : 0L;
    }

}

