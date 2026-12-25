package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.PaasAppKeyService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.client.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyUpdateReq;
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
 * paas秘钥管理相关
 *
 * @create 2024/11/29 10:25
 */
@RestController
@RequestMapping("/paasAppKey")
public class PaasAppKeyController {


    @Autowired
    private PaasAppKeyService paasAppKeyService;

    /**
     * 新增
     */
    @PostMapping("/add")
    public BaseResponse<PaasAppKeyDTO> add(@RequestBody PaasAppKeyAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        PaasAppKeyDTO dto = paasAppKeyService.insert(req);

        return ApiRequestSession.createResponse(id -> BaseResponse.build(dto));
    }

    /**
     * 更新
     */
    @PostMapping("/update")
    public BaseResponse<PaasAppKeyDTO> update(@RequestBody PaasAppKeyUpdateReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        PaasAppKeyDTO dto = paasAppKeyService.update(req);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(dto));
    }

    /**
     * 删除
     */
    @DeleteMapping("/delete")
    public BaseResponse<Boolean> delete(Long id) throws BizException {
        AssertUtils.isNotNull(id, "id不能为空");
        paasAppKeyService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 分页查询
     *
     * @return
     */
    @GetMapping("/page")
    public BasePageResponse<PaasAppKeyDTO> page(PaasAppKeyPageReq req) {
        PageResponseDto<PaasAppKeyDTO> page = paasAppKeyService.page(req);
        if (page == null || CollectionUtils.isEmpty(page.getContent())) {
            return new BasePageResponse<>(new BasePageData<>(false, Collections.emptyList(), 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.getContent(), page.getPageSize(), page.getPageNo(), page.getTotalCount().longValue()));
    }

}
