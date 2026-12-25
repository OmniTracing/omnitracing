package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.repository.domain.AlertDatasourcePO;
import io.omnitracing.alerthub.service.AlertDatasourceService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.ApiRequestSession;
import io.omnitracing.alerthub.web.controller.resp.IntegrationDatasourceVO;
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
import java.util.List;
import java.util.stream.Collectors;

/**
 * 集成数据源相关
 *
 * @create 2024/3/14 19:36
 */
@Slf4j
@RestController
@RequestMapping("/alert/integration/datasource")
public class IntegrationDatasourceController {

    @Autowired
    private AlertDatasourceService alertDatasourceService;

    /**
     * 获取支持的基础类型
     *
     * @return
     */
    @GetMapping("/list")
    public BaseResponse<List<IntegrationDatasourceVO>> list() {
        List<AlertDatasourcePO> poList = alertDatasourceService.listAll();
        if (CollectionUtils.isEmpty(poList)) {
            return BaseResponse.build(Collections.emptyList());
        }
        return BaseResponse.build(poList.stream().map(AlertDatasourcePO::po2vo).collect(Collectors.toList()));
    }

    /**
     * 通过类型查询
     *
     * @return
     */
    @GetMapping("/getByType")
    public BaseResponse<IntegrationDatasourceVO> getByType(String type) {
        AlertDatasourcePO po = alertDatasourceService.getByType(type);
        if (po == null) {
            return ApiRequestSession.createResponse(id -> BaseResponse.build(null));
        }
        return ApiRequestSession.createResponse(id -> BaseResponse.build(po.po2vo()));
    }

    /**
     * 新增集成
     */
    @PostMapping("/add")
    public BaseResponse<IntegrationDatasourceVO> add(@RequestBody IntegrationDatasourceVO request) throws BizException {
        AssertUtils.isNotNull(request, "请求不能为空");
        AlertDatasourcePO po = alertDatasourceService.insert(request);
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
        alertDatasourceService.delete(id);
        return ApiRequestSession.createResponse(o -> BaseResponse.build(true));
    }

    /**
     * 更新记录
     */
    @PostMapping("/update")
    public BaseResponse<Boolean> update(@RequestBody IntegrationDatasourceVO request) throws BizException {
        AssertUtils.isNotNull(request, "请求不能为空");
        alertDatasourceService.update(request);
        return ApiRequestSession.createResponse(id -> BaseResponse.build(true));
    }

}
