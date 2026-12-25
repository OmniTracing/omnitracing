package io.omnitracing.observation.datacollector.dto;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * @date 2025/12/9
 * @description sql优化建议DTO
 */
@Data
public class UserSqlAdviceDTO implements Serializable {

    //优化建议详情
    private List<SqlAdviceDetailDTO> sqlAdviceDetailDTOs;
    //explain信息
    private SqlExplainDTO sqlExplainDTO;
    private String Comments;
    private String SqlText;
    private String Schema;
    private String Tables;
    private SqlCostDTO Cost;
    private String RequestId;
}
