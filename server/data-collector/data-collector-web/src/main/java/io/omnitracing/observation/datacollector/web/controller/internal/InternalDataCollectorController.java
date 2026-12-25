package io.omnitracing.observation.datacollector.web.controller.internal;

import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.base.response.BaseResponse;
import com.tcd.infra.dto.response.BaseRpcResponse;
import com.tcd.infra.dto.response.PageResponseDto;
import io.omnitracing.observation.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.observation.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.observation.datacollector.dto.PaasMetricDTO;
import io.omnitracing.observation.datacollector.dto.RegionDTO;
import io.omnitracing.observation.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.observation.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.UserSqlAdviceDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasAppKeyUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.observation.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.observation.datacollector.dto.req.TencentInstancePageReq;
import io.omnitracing.observation.datacollector.facade.PaasAppKeyFacade;
import io.omnitracing.observation.datacollector.facade.PaasInstanceFacade;
import io.omnitracing.observation.datacollector.facade.PaasMetricFacade;
import io.omnitracing.observation.datacollector.facade.RelationSvrPaasFacade;
import io.omnitracing.observation.datacollector.facade.TencentCloudApiFacade;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;

/**
 * Internal HTTP facade of data-collector for service-to-service callers (alerthub).
 *
 * <p>Replaces the Dubbo {@code *Facade} interfaces. One endpoint per former facade method,
 * same inputs and same payloads; the {@code BaseRpcResponse}/{@code PageResponseDto} envelope
 * is re-wrapped into the common {@link BaseResponse} ({@code code:"200"} on success,
 * business errors surface through {@code GlobalExceptionConfig} with a non-200 code).
 *
 * <p>The endpoints delegate to the existing Spring beans implementing the facade interfaces,
 * so response assembly (paging, region name lookup, selected flag, SQL advice conversion) is
 * shared with the Dubbo path while it is still present.
 *
 * <p>Request parameters are always sent as a JSON body (POST) so the wire contract does not
 * depend on {@code -parameters} being enabled at compile time.
 */
@RestController
@RequestMapping("/internal/v1/data-collector")
@Slf4j
public class InternalDataCollectorController {

    @Autowired
    private PaasInstanceFacade paasInstanceFacade;

    @Autowired
    private PaasAppKeyFacade paasAppKeyFacade;

    @Autowired
    private RelationSvrPaasFacade relationSvrPaasFacade;

    @Autowired
    private PaasMetricFacade paasMetricFacade;

    @Autowired
    private TencentCloudApiFacade tencentCloudApiFacade;

    // ---------------------------------------------------------------- PaasInstanceFacade (10)

    @PostMapping("/paas-instance/save-batch")
    public BaseResponse<List<PaasInstanceDTO>> saveBatch(@RequestBody PaasInstanceAddReq req) {
        return wrap(paasInstanceFacade.saveBatch(req));
    }

    @PostMapping("/paas-instance/update")
    public BaseResponse<PaasInstanceDTO> update(@RequestBody PaasInstanceUpdateReq req) {
        return wrap(paasInstanceFacade.update(req));
    }

    @PostMapping("/paas-instance/delete")
    public BaseResponse<Boolean> delete(@RequestBody DeleteReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        return wrap(paasInstanceFacade.delete(req.getId(), req.getOperator()));
    }

    @PostMapping("/paas-instance/page")
    public BaseResponse<PageResponseDto<PaasInstanceDTO>> page(@RequestBody PaasInstancePageReq req) {
        return BaseResponse.build(paasInstanceFacade.page(req));
    }

    @PostMapping("/paas-instance/list-by-instance-id")
    public BaseResponse<List<PaasInstanceDTO>> listByInstanceId(@RequestBody EnvIdsReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(paasInstanceFacade.listByInstanceId(req.getEnv(), req.getIds()));
    }

    @PostMapping("/paas-instance/list-region")
    public BaseResponse<List<RegionDTO>> listRegion() {
        return wrap(paasInstanceFacade.listRegion());
    }

    @PostMapping("/paas-instance/query-tencent-instance")
    public BaseResponse<PageResponseDto<TencentPaasInstanceDTO>> queryTencentInstance(@RequestBody TencentInstancePageReq req) {
        return BaseResponse.build(paasInstanceFacade.queryTencentInstance(req));
    }

    @PostMapping("/paas-instance/list-instance-type")
    public BaseResponse<List<PaasInstanceTypeInfoDTO>> listInstanceType(@RequestBody EnvGroupReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(paasInstanceFacade.listInstanceType(req.getEnv(), req.getGroupId()));
    }

    @PostMapping("/paas-instance/list-by-instance-ip-list")
    public BaseResponse<List<PaasInstanceDTO>> listByInstanceIpList(@RequestBody IpsReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(paasInstanceFacade.listByInstanceIpList(req.getIps()));
    }

    @PostMapping("/paas-instance/list-by-env")
    public BaseResponse<List<PaasInstanceDTO>> listByEnv(@RequestBody EnvReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(paasInstanceFacade.listByEnv(req.getEnv()));
    }

    // ---------------------------------------------------------------- PaasAppKeyFacade (4)

    @PostMapping("/paas-app-key/add")
    public BaseResponse<PaasAppKeyDTO> addAppKey(@RequestBody PaasAppKeyAddReq req) {
        return wrap(paasAppKeyFacade.add(req));
    }

    @PostMapping("/paas-app-key/update")
    public BaseResponse<PaasAppKeyDTO> updateAppKey(@RequestBody PaasAppKeyUpdateReq req) {
        return wrap(paasAppKeyFacade.update(req));
    }

    @PostMapping("/paas-app-key/delete")
    public BaseResponse<Boolean> deleteAppKey(@RequestBody DeleteReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        AssertUtils.isNotNull(req.getId(), "id不能为空");
        return wrap(paasAppKeyFacade.delete(req.getId(), req.getOperator()));
    }

    @PostMapping("/paas-app-key/page")
    public BaseResponse<PageResponseDto<PaasAppKeyDTO>> pageAppKey(@RequestBody PaasAppKeyPageReq req) {
        return BaseResponse.build(paasAppKeyFacade.page(req));
    }

    // ---------------------------------------------------------------- RelationSvrPaasFacade (3)

    @PostMapping("/relation-svr-paas/save")
    public BaseResponse<Boolean> saveRelation(@RequestBody RelationSvrPaasSaveReq req) {
        return wrap(relationSvrPaasFacade.save(req));
    }

    @PostMapping("/relation-svr-paas/list-all-by-group-id")
    public BaseResponse<List<RelationSvrPaasDTO>> listAllByGroupId(@RequestBody EnvGroupReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(relationSvrPaasFacade.listAllByGroupId(req.getEnv(), req.getGroupId()));
    }

    @PostMapping("/relation-svr-paas/list-all")
    public BaseResponse<List<RelationSvrPaasDTO>> listAll(@RequestBody EnvReq req) {
        AssertUtils.isNotNull(req, "请求参数不能为空");
        return wrap(relationSvrPaasFacade.listAll(req.getEnv()));
    }

    // ---------------------------------------------------------------- PaasMetricFacade (1)

    @PostMapping("/paas-metric/list-all-for-dashboard")
    public BaseResponse<List<PaasMetricDTO>> listAllForDashBoard() {
        return wrap(paasMetricFacade.listAllForDashBoard());
    }

    // ---------------------------------------------------------------- TencentCloudApiFacade (1)

    @PostMapping("/tencent-cloud-api/sql-advice")
    public BaseResponse<UserSqlAdviceDTO> getSqlAdvice(@RequestBody SqlAdviceReqDTO req) {
        return wrap(tencentCloudApiFacade.getSqlAdvice(req));
    }

    private static <T> BaseResponse<T> wrap(BaseRpcResponse<T> rpc) {
        if (rpc == null) {
            return BaseResponse.build();
        }
        if (!rpc.isSuccess()) {
            throw new BusinessException(rpc.getCode(), rpc.getMessage());
        }
        return BaseResponse.build(rpc.getData());
    }

    /** Params: {@code id}, {@code operator}. */
    public static class DeleteReq {
        private Long id;
        private String operator;

        public Long getId() {
            return id;
        }

        public void setId(Long id) {
            this.id = id;
        }

        public String getOperator() {
            return operator;
        }

        public void setOperator(String operator) {
            this.operator = operator;
        }
    }

    /** Params: {@code env}, {@code ids}. */
    public static class EnvIdsReq {
        private String env;
        private List<String> ids = Collections.emptyList();

        public String getEnv() {
            return env;
        }

        public void setEnv(String env) {
            this.env = env;
        }

        public List<String> getIds() {
            return ids;
        }

        public void setIds(List<String> ids) {
            this.ids = ids;
        }
    }

    /** Params: {@code env}, {@code groupId}. */
    public static class EnvGroupReq {
        private String env;
        private Long groupId;

        public String getEnv() {
            return env;
        }

        public void setEnv(String env) {
            this.env = env;
        }

        public Long getGroupId() {
            return groupId;
        }

        public void setGroupId(Long groupId) {
            this.groupId = groupId;
        }
    }

    /** Params: {@code ips}. */
    public static class IpsReq {
        private List<String> ips = Collections.emptyList();

        public List<String> getIps() {
            return ips;
        }

        public void setIps(List<String> ips) {
            this.ips = ips;
        }
    }

    /** Params: {@code env}. */
    public static class EnvReq {
        private String env;

        public String getEnv() {
            return env;
        }

        public void setEnv(String env) {
            this.env = env;
        }
    }
}
