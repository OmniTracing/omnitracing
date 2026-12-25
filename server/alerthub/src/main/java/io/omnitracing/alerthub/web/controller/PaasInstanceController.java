package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.PaasInstanceService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.PaasInstanceVO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RegionDTO;
import io.omnitracing.alerthub.client.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.TencentInstancePageReq;
import org.apache.commons.collections4.CollectionUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

/**
 * paas服务实例管理
 *
 * @create 2024/11/29 11:09
 */
@RestController
@RequestMapping("/paasInstance")
public class PaasInstanceController {

    @Autowired
    private PaasInstanceService paasInstanceService;

    /**
     * 新增
     */
    @PostMapping("/add")
    public BaseResponse<List<PaasInstanceDTO>> add(@RequestBody PaasInstanceAddReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        List<PaasInstanceDTO> dto = paasInstanceService.saveBatch(req);

        return ApiRequestSession.createResponse(id -> BaseResponse.build(dto));
    }

    /**
     * 更新
     */
    @PostMapping("/update")
    public BaseResponse<PaasInstanceDTO> update(@RequestBody PaasInstanceUpdateReq req) throws BizException {
        AssertUtils.isNotNull(req, "请求不能为空");
        PaasInstanceDTO dto = paasInstanceService.update(req);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(dto));
    }

    /**
     * 删除
     */
    @DeleteMapping("/delete")
    public BaseResponse<Boolean> delete(Long id) throws BizException {
        AssertUtils.isNotNull(id, "id不能为空");
        paasInstanceService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 分页查询
     *
     * @return
     */
    @GetMapping("/page")
    public BasePageResponse<PaasInstanceVO> page(PaasInstancePageReq req) {
        PageResponseDto<PaasInstanceVO> page = paasInstanceService.page(req);
        if (page == null || CollectionUtils.isEmpty(page.getContent())) {
            return new BasePageResponse<>(new BasePageData<>(false, Collections.emptyList(), 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.getContent(), page.getPageSize(), page.getPageNo(), page.getTotalCount().longValue()));
    }

    /**
     * 查询所有区域信息
     *
     * @return
     */
    @GetMapping("/listRegion")
    public BaseResponse<List<RegionDTO>> listRegion() {
        List<RegionDTO> list = paasInstanceService.listRegion();
        return ApiRequestSession.createResponse(o -> BaseResponse.build(list));
    }

    /**
     * 查询腾讯云实例列表
     *
     * @return
     */
    @GetMapping("/queryTencentInstance")
    public BasePageResponse<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req) {
        PageResponseDto<TencentPaasInstanceDTO> page = paasInstanceService.queryTencentInstance(req);
        if (page == null || CollectionUtils.isEmpty(page.getContent())) {
            return new BasePageResponse<>(new BasePageData<>(false, Collections.emptyList(), 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.getContent(), page.getPageSize(), page.getPageNo(), page.getTotalCount().longValue()));
    }

    /**
     * 获取实例类型和数量
     *
     * @return
     */
    @GetMapping("/listInstanceType")
    public BaseResponse<List<PaasInstanceTypeInfoDTO>> listInstanceType(@RequestParam("env") String env, @RequestParam("groupId") Long groupId) {
        List<PaasInstanceTypeInfoDTO> list = paasInstanceService.listInstanceType(env, groupId);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(list));
    }

    /**
     * 根据ip和port获取实例信息
     *
     * @return
     */
    @GetMapping("/getByIpAndPort")
    public BaseResponse<PaasInstanceDTO> getByIpAndPort(@RequestParam("type") String type, @RequestParam("env") String env, @RequestParam("ip") String ip, @RequestParam("port") Integer port) {
        PaasInstanceDTO info = paasInstanceService.getByIpAndPort(env, ip, port);
        if (info == null) {
            return ApiRequestSession.createResponse(o -> BaseResponse.build(new PaasInstanceDTO()));
        }
        return ApiRequestSession.createResponse(o -> BaseResponse.build(info));
    }

}
