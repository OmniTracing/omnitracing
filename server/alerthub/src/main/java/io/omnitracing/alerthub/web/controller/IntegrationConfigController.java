package io.omnitracing.alerthub.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.GroupIntegrationPO;
import io.omnitracing.alerthub.service.impl.AlertIntegrationConfigService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.req.AlertGroupIntegrationPageReq;
import io.omnitracing.alerthub.web.controller.req.AlertIntegrationConfigEditReq;
import io.omnitracing.alerthub.web.controller.resp.AlertIntegrationConfigVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 告警集成配置
 *
 * @create 2024/2/28 15:08
 */
@Slf4j
@RestController
@RequestMapping("/alert/integration/config")
public class IntegrationConfigController {

    @Autowired
    private AlertIntegrationConfigService alertIntegrationConfigService;

    /**
     * 新增集成
     */
    @PostMapping("/add")
    public BaseResponse<AlertIntegrationConfigVO> add(@RequestBody AlertIntegrationConfigEditReq request) throws BizException {
        AssertUtils.isNotNull(request, "请求不能为空");
        GroupIntegrationPO po = alertIntegrationConfigService.insert(request);
        if (po != null) {
            return ApiRequestSession.createResponse(id -> BaseResponse.build(po.po2vo()));
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(null));
    }


    /**
     * 删除集成
     */
    @DeleteMapping("/delete")
    public BaseResponse<Boolean> delete(Long id) throws BizException {
        AssertUtils.isNotNull(id, "id不能为空");
        alertIntegrationConfigService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 更新记录
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody AlertIntegrationConfigEditReq request) throws BizException {
        AssertUtils.isNotNull(request, "请求不能为空");
        alertIntegrationConfigService.update(request);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

    /**
     * 获取集成列表
     *
     * @param req
     * @return
     */
    @GetMapping("/page")
    public BasePageResponse<AlertIntegrationConfigVO> page(AlertGroupIntegrationPageReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        Page<AlertIntegrationConfigVO> page = alertIntegrationConfigService.page(req);
        if (page == null) {
            return new BasePageResponse<>(new BasePageData<>(false, null, 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.hasNext(), page.getRecords(), page.getTotal()));
    }


    /**
     * 通过ID获取详情
     *
     * @param id
     * @return
     */
    @GetMapping("/get")
    public BaseResponse<AlertIntegrationConfigVO> get(Long id) throws BizException {
        AssertUtils.isNotNull(id, "请求ID不能为空");
        AlertIntegrationConfigVO vo = alertIntegrationConfigService.get(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(vo));
    }
}
