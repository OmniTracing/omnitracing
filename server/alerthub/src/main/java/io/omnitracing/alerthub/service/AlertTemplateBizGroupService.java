package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.repository.domain.AlertTemplateBizGroupPO;

import java.util.List;


/**
 * @create 2024/3/21 15:27
 * @description 告警模版业务组service
 */
public interface AlertTemplateBizGroupService {


    void deleteByTemplateId(Long templateId);

    /**
     * 插入记录
     *
     * @param alertTemplateBizGroupPOList
     */
    void batchAdd(List<AlertTemplateBizGroupPO> alertTemplateBizGroupPOList);

    /**
     * 根据模版id查询在使用的业务组信息
     *
     * @param templateId
     * @return
     */
    List<Long> queryBizGroupIdByTemplateId(Long templateId);

    /**
     * 根据业务组id批量查询
     *
     * @param bizGroupIdList
     * @return
     */
    List<AlertTemplateBizGroupPO> queryInBizGroupIdList(List<Long> bizGroupIdList);
}
