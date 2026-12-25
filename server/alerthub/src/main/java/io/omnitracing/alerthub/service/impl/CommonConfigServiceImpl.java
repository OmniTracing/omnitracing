package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.enums.CommonConfigCodeEnum;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.BizGroupPO;
import io.omnitracing.alerthub.service.BusiGroupService;
import io.omnitracing.alerthub.service.CommonConfigService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.CommonConfigReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateGroupRespVO;
import io.omnitracing.alerthub.web.controller.resp.BizGroupRespVO;
import io.omnitracing.alerthub.web.controller.resp.CommonConfigRespVO;
import io.omnitracing.alerthub.web.controller.resp.NotifyScriptTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/4/3 15:07
 * @description
 */
@Service
public class CommonConfigServiceImpl implements CommonConfigService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private BusiGroupService busiGroupService;


    @Override
    public CommonConfigRespVO getConfig(CommonConfigReqVO commonConfigReqVO) {
        AssertUtils.isNotNull(commonConfigReqVO,PARAM_ERROR.getMessage());
        CommonConfigRespVO commonConfigRespVO = new CommonConfigRespVO();
        for (Integer code : commonConfigReqVO.getCodeList()) {
            if(CommonConfigCodeEnum.TEMPLATE_DOCS_URL_CODE.getCode().equals(code)) {
                commonConfigRespVO.setTemplateDosContent(apolloApplicationConfig.getTemplateDosContent());
            } else if (CommonConfigCodeEnum.NOTIFY_TEMPLATE_CODE.getCode().equals(code)) {
                commonConfigRespVO.setNotifyScriptTemplates(JSON.parseArray(apolloApplicationConfig.getNotifyScriptTemplate(), NotifyScriptTemplate.class));
            } else if (CommonConfigCodeEnum.MY_BUSI_GROUP_CODE.getCode().equals(code)) {
                List<BizGroupPO> bizGroupPOList = busiGroupService.queryByUsername(UserUtil.getUsername());
                List<BizGroupRespVO> canUseBusiGroupList = bizGroupPOList.stream().map(alertTemplateGroupRespVO -> new BizGroupRespVO(alertTemplateGroupRespVO.getId(), alertTemplateGroupRespVO.getName())).collect(Collectors.toList());
                commonConfigRespVO.setMyBusiGroupNamelist(canUseBusiGroupList);
            }else if (CommonConfigCodeEnum.NOTIFY_EXAMPLE_TEMPLATE.getCode().equals(code)){
                commonConfigRespVO.setNotifyExampleTemplate(apolloApplicationConfig.getNotifyExampleTemplate());
            }
        }
        return commonConfigRespVO;
    }
}
