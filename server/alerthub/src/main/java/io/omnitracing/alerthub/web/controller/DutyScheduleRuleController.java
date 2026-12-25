package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.HubDutyScheduleRulePO;
import io.omnitracing.alerthub.service.DutyScheduleRuleService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleRuleVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 值班规则配置
 * @create 2024/9/5 19:34
 */
@Slf4j
@RestController
@RequestMapping("/dutyScheduleRule")
public class DutyScheduleRuleController {

    @Autowired
    private DutyScheduleRuleService dutyScheduleRuleService;

    /**
     * 新增
     */
    @PostMapping("/add")
    public BaseResponse<HubDutyScheduleRuleVO> add(@RequestBody DutyScheduleRuleAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        HubDutyScheduleRulePO po = dutyScheduleRuleService.insert(req);
        if (po != null) {
            return ApiRequestSession.createResponse(id -> BaseResponse.build(po.model2vo()));
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(null));
    }

    /**
     * 更新
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody DutyScheduleRuleAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        dutyScheduleRuleService.update(req);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

    /**
     * 删除
     */
    @DeleteMapping("/delete")
    public BaseResponse<Boolean> delete(Long id) throws BizException {
        AssertUtils.isNotNull(id, "id不能为空");
        dutyScheduleRuleService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 查询所有的规则
     *
     * @return
     */
    @GetMapping("/list")
    public BaseResponse<List<HubDutyScheduleRuleVO>> list(DutyScheduleRuleReq req) {
        List<HubDutyScheduleRuleVO> list = dutyScheduleRuleService.query(req);
        return BaseResponse.build(list);
    }

}
