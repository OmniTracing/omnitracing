package io.omnitracing.observation.datacollector.web.facade.impl;

import org.springframework.stereotype.Service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.SqlAdviceDetailDTO;
import io.omnitracing.observation.datacollector.dto.SqlCostDTO;
import io.omnitracing.observation.datacollector.dto.SqlExplainDTO;
import io.omnitracing.observation.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.observation.datacollector.dto.UserSqlAdviceDTO;
import io.omnitracing.observation.datacollector.facade.TencentCloudApiFacade;
import io.omnitracing.observation.datacollector.web.service.TencentcloudService;
import com.tencentcloudapi.dbbrain.v20210527.models.DescribeUserSqlAdviceResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

/**
 * @date 2025/11/28
 * @description 对接腾讯云相关平台接口
 */
@Service
@Slf4j
public class TencentCloudApiFacadeImpl implements TencentCloudApiFacade {

    @Autowired
    private TencentcloudService tencentcloudService;

    @Override
    public BaseRpcResponse<UserSqlAdviceDTO> getSqlAdvice(SqlAdviceReqDTO sqlAdviceReqDTO) {
        DescribeUserSqlAdviceResponse sqlAdviceResponse = tencentcloudService.getSqlAdvice(sqlAdviceReqDTO);
        return BaseRpcResponse.build(convertFromDescribeUserSqlAdviceResponse(sqlAdviceResponse));
    }

    /**
     * 转换sql优化对象
     *
     * @param sqlAdviceResponse
     * @return
     */
    private static UserSqlAdviceDTO convertFromDescribeUserSqlAdviceResponse(DescribeUserSqlAdviceResponse sqlAdviceResponse) {
        if (sqlAdviceResponse == null) {
            return null;
        }
        UserSqlAdviceDTO result = new UserSqlAdviceDTO();
        BeanUtils.copyProperties(sqlAdviceResponse, result);
        if (StringUtils.isNotBlank(sqlAdviceResponse.getAdvices())) {
            List<SqlAdviceDetailDTO> advices = JSON.parseArray(sqlAdviceResponse.getAdvices(), SqlAdviceDetailDTO.class);
            result.setSqlAdviceDetailDTOs(advices);
        }
        if (StringUtils.isNotBlank(sqlAdviceResponse.getCost())) {
            SqlCostDTO sqlCostDTO = JSON.parseObject(sqlAdviceResponse.getCost(), SqlCostDTO.class);
            result.setCost(sqlCostDTO);
        }
        if (StringUtils.isNotBlank(sqlAdviceResponse.getSqlPlan())) {
            SqlExplainDTO explainDTO = JSON.parseObject(sqlAdviceResponse.getSqlPlan(), SqlExplainDTO.class);
            result.setSqlExplainDTO(explainDTO);
        }
        return result;
    }

}
