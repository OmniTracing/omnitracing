package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.SmartMatchReqBO;
import io.omnitracing.alerthub.common.enums.ResourceTypeEnum;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.SubscribeResourcePO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceReqVO;
import io.omnitracing.alerthub.web.controller.resp.SubscribeResourceRespVO;

import java.util.List;

/**
 * @create 2024/4/9 11:10
 * @description 资源订阅service
 */
public interface SubscribeResourceService {

    /**
     * 订阅资源查询
     *
     * @param subscribeResourceReqVO
     * @return
     */
    BasePageResponse<SubscribeResourceRespVO> list(SubscribeResourceReqVO subscribeResourceReqVO);


    /**
     * 资源分页查询
     *
     * @param subscribeResourceReqVO
     * @return
     */
    BasePageResponse<SubscribeResourceRespVO> queryMySubscribe(SubscribeResourceReqVO subscribeResourceReqVO);

    /**
     * 订阅资源
     *
     * @param subscribeResourceReqVO
     * @return
     */
    BaseResponse<Boolean> subscribe(SubscribeResourceReqVO subscribeResourceReqVO);

    /**
     * 查询指定人的订阅资源
     *
     * @param smartMatchReqBO
     * @return
     */
    List<SubscribeResourcePO> smartMatch(SmartMatchReqBO smartMatchReqBO);

    /**
     * 取消订阅
     *
     * @param subscribeResourceReqVO
     * @return
     */
    BaseResponse<Boolean> unSubscribe(SubscribeResourceReqVO subscribeResourceReqVO);


    /**
     * 订阅资源批量查询
     *
     * @param resourceNameList
     * @param resourceType
     * @return
     */
    List<SubscribeResourcePO> batchQuery(List<String> resourceNameList, String resourceType, Long userId);

    /**
     * 罗列资源名称
     *
     * @param resourceType
     * @return
     */
    BaseResponse<List<String>> labelsType(ResourceTypeEnum resourceType);
}
