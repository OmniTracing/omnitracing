package io.omnitracing.alerthub.service.impl;

import io.omnitracing.alerthub.service.TencentCloudService;
import io.omnitracing.alerthub.client.datacollector.DataCollectorClient;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.controller.req.SlowSqlAdviceReqVO;
import io.omnitracing.alerthub.config.exception.BusinessException;
import io.omnitracing.alerthub.web.controller.resp.UserSqlAdviceDetailVO;
import io.omnitracing.alerthub.web.controller.resp.UserSqlAdviceVO;
import io.omnitracing.alerthub.client.datacollector.dto.SqlAdviceDetailDTO;
import io.omnitracing.alerthub.client.datacollector.dto.UserSqlAdviceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.SqlAdviceReqDTO;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @date 2025/12/9
 * @description 腾讯云接口service调用
 */
@Service
public class TencentCloudServiceImpl implements TencentCloudService {

    @Autowired
    private DataCollectorClient dataCollectorClient;

    private final static String SQL_TEXT_KEY = "SqlText";
    private final static String ADVICE_NAME_FORMAT = "优化建议-%s";

    @Override
    public UserSqlAdviceVO getUserSqlAdvice(SlowSqlAdviceReqVO slowSqlAdviceReqVO) {
        SqlAdviceReqDTO sqlAdviceReqDTO = new SqlAdviceReqDTO();
        sqlAdviceReqDTO.setSql(slowSqlAdviceReqVO.getSql());
        sqlAdviceReqDTO.setInstanceId(slowSqlAdviceReqVO.getDbInstanceId());
        sqlAdviceReqDTO.setSchema(slowSqlAdviceReqVO.getSchema());
        sqlAdviceReqDTO.setRegion(slowSqlAdviceReqVO.getRegion());
        UserSqlAdviceDTO userSqlAdviceDTO;
        try {
            userSqlAdviceDTO = dataCollectorClient.getSqlAdvice(sqlAdviceReqDTO);
        } catch (IOException e) {
            throw new BusinessException("sql优化建议获取失败", e);
        }
        if (userSqlAdviceDTO == null || CollectionUtils.isEmpty(userSqlAdviceDTO.getSqlAdviceDetailDTOs())) {
            return null;
        }
        UserSqlAdviceVO userSqlAdviceVO = new UserSqlAdviceVO();
        //sql优化建议
        List<UserSqlAdviceDetailVO> userSqlAdviceDetailList = new ArrayList<>();
        int index = 1;
        for (SqlAdviceDetailDTO sqlAdviceDetailDTO : userSqlAdviceDTO.getSqlAdviceDetailDTOs()) {
            List<Map<String, String>> adviceKeyMap = sqlAdviceDetailDTO.getKeys();
            for (Map<String, String> eachAdvice : adviceKeyMap) {
                if (eachAdvice.containsKey(SQL_TEXT_KEY)) {
                    UserSqlAdviceDetailVO userSqlAdviceDetailVO = new UserSqlAdviceDetailVO();
                    userSqlAdviceDetailVO.setName(String.format(ADVICE_NAME_FORMAT, index));
                    userSqlAdviceDetailVO.setAdvice(eachAdvice.get(SQL_TEXT_KEY));
                    userSqlAdviceDetailList.add(userSqlAdviceDetailVO);
                    index++;
                }
            }
        }
        userSqlAdviceVO.setUserSqlAdviceDetailList(userSqlAdviceDetailList);
        return userSqlAdviceVO;
    }
}
