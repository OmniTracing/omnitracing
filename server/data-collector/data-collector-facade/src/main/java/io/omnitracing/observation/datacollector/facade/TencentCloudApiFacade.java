package io.omnitracing.observation.datacollector.facade;

import com.tcd.infra.dto.response.BaseRpcResponse;
import io.omnitracing.observation.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.observation.datacollector.dto.UserSqlAdviceDTO;

/**
 * @date 2025/11/28
 * @description 腾讯云平台api相关facade接口
 */
public interface TencentCloudApiFacade {


    /**
     * 返回慢sql优化建议
     *
     * @param sqlAdviceReqDTO
     * @return
     */
    BaseRpcResponse<UserSqlAdviceDTO> getSqlAdvice(SqlAdviceReqDTO sqlAdviceReqDTO);
}
