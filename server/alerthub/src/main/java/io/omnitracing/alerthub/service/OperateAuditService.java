package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.repository.domain.HubOperateAuditPO;
import io.omnitracing.alerthub.web.controller.req.OperateAuditReq;

import java.util.List;

/**
 * 操作记录
 * @create 2023/12/21 20:12
 */
public interface OperateAuditService {

    /**
     * 新增操作记录
     *
     * @param entity
     */
    void insert(HubOperateAuditPO entity);

    /**
     * 批量新增
     * @param list
     */
    void batchInsert(List<HubOperateAuditPO> list);

    /**
     * 分页查询
     * @param req
     * @return
     */
    Page<HubOperateAuditPO> page(OperateAuditReq req);

    /**
     * 根据id查询最新的操作记录
     *
     * @param refId
     * @param type
     * @return
     */
    HubOperateAuditPO queryLatestRecordByRefId(String refId, String type);

    /**
     * 根据refId查询操作记录
     *
     * @param refIds
     * @return
     */
    List<HubOperateAuditPO> queryInRefId(List<String> refIds);

    /**
     * 根据ID范围查询
     *
     * @param minId
     * @param maxId
     * @param size
     * @return
     */
    List<HubOperateAuditPO> listBetweenId(Long minId, Long maxId, int size);

    /**
     * 获取dayGap天之前的最新ID
     *
     * @param dayGap 天数
     */
    Long getMaxIdBeforeDayGap(int dayGap);
}
