package io.omnitracing.alerthub.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.HubDutySchedulePO;
import io.omnitracing.alerthub.service.DutyScheduleService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutySchedulePageReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleVO;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;

/**
 * 值班管理配置页面
 *
 * @create 2024/9/9 14:40
 */
@Slf4j
@RestController
@RequestMapping("/dutySchedule")
public class DutyScheduleController {

    @Autowired
    private DutyScheduleService dutyScheduleService;

    /**
     * 新增
     */
    @PostMapping("/add")
    public BaseResponse<HubDutyScheduleVO> add(@RequestBody DutyScheduleAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        HubDutySchedulePO po = dutyScheduleService.insert(req);
        if (po != null) {
            return ApiRequestSession.createResponse(id -> BaseResponse.build(po.model2vo()));
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(null));
    }

    /**
     * 更新
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody DutyScheduleAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        dutyScheduleService.update(req);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

    /**
     * 删除
     */
    @DeleteMapping("/delete")
    public BaseResponse<Boolean> delete(Long id) throws BizException {
        AssertUtils.isNotNull(id, "id不能为空");
        dutyScheduleService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 分页查询
     *
     * @return
     */
    @GetMapping("/page")
    public BasePageResponse<HubDutyScheduleVO> page(DutySchedulePageReq req) {
        Page<HubDutyScheduleVO> page = dutyScheduleService.page(req);
        if (page == null || CollectionUtils.isEmpty(page.getRecords())) {
            return new BasePageResponse<>(new BasePageData<>(false, Collections.emptyList(), 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.hasNext(), page.getRecords(), page.getTotal()));
    }

}
