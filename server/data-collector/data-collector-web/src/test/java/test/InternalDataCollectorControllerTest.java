package test;

import com.tcd.infra.dto.response.BaseRpcResponse;
import com.tcd.infra.dto.response.PageResponseDto;
import io.omnitracing.observation.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.RegionDTO;
import io.omnitracing.observation.datacollector.facade.PaasAppKeyFacade;
import io.omnitracing.observation.datacollector.facade.PaasInstanceFacade;
import io.omnitracing.observation.datacollector.facade.PaasMetricFacade;
import io.omnitracing.observation.datacollector.facade.RelationSvrPaasFacade;
import io.omnitracing.observation.datacollector.facade.TencentCloudApiFacade;
import io.omnitracing.observation.datacollector.web.config.GlobalExceptionConfig;
import io.omnitracing.observation.datacollector.web.controller.internal.InternalDataCollectorController;
import io.omnitracing.observation.datacollector.dto.PaasMetricDTO;
import io.omnitracing.observation.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.observation.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.observation.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.observation.datacollector.dto.req.TencentInstancePageReq;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Wire contract of the internal data-collector HTTP endpoints that alerthub now calls
 * instead of Dubbo facades.
 */
public class InternalDataCollectorControllerTest {

    private PaasInstanceFacade paasInstanceFacade;
    private PaasAppKeyFacade paasAppKeyFacade;
    private RelationSvrPaasFacade relationSvrPaasFacade;
    private PaasMetricFacade paasMetricFacade;
    private TencentCloudApiFacade tencentCloudApiFacade;
    private MockMvc mvc;

    @BeforeEach
    public void setUp() {
        paasInstanceFacade = mock(PaasInstanceFacade.class);
        paasAppKeyFacade = mock(PaasAppKeyFacade.class);
        relationSvrPaasFacade = mock(RelationSvrPaasFacade.class);
        paasMetricFacade = mock(PaasMetricFacade.class);
        tencentCloudApiFacade = mock(TencentCloudApiFacade.class);

        InternalDataCollectorController controller = new InternalDataCollectorController();
        ReflectionTestUtils.setField(controller, "paasInstanceFacade", paasInstanceFacade);
        ReflectionTestUtils.setField(controller, "paasAppKeyFacade", paasAppKeyFacade);
        ReflectionTestUtils.setField(controller, "relationSvrPaasFacade", relationSvrPaasFacade);
        ReflectionTestUtils.setField(controller, "paasMetricFacade", paasMetricFacade);
        ReflectionTestUtils.setField(controller, "tencentCloudApiFacade", tencentCloudApiFacade);

        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionConfig())
                .build();
    }

    @Test
    public void listRegionWrapsDataInSuccessEnvelope() throws Exception {
        RegionDTO region = new RegionDTO();
        region.setRegion("ap-guangzhou");
        region.setName("广州");
        when(paasInstanceFacade.listRegion())
                .thenReturn(BaseRpcResponse.build(Collections.singletonList(region)));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/list-region"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data[0].region").value("ap-guangzhou"))
                .andExpect(jsonPath("$.data[0].name").value("广州"));
    }

    @Test
    public void nullRpcDataIsSerializedAsNullWithSuccessCode() throws Exception {
        when(paasInstanceFacade.listByEnv("uat")).thenReturn(BaseRpcResponse.build(null));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/list-by-env")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"uat\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data").doesNotExist());
        verify(paasInstanceFacade).listByEnv("uat");
    }

    @Test
    public void pageCarriesPageFieldsAndContent() throws Exception {
        PaasInstanceDTO dto = new PaasInstanceDTO();
        dto.setInstanceId("cdb-abc");
        PageResponseDto<PaasInstanceDTO> page = new PageResponseDto<>(2, 20, 35, Collections.singletonList(dto));
        when(paasInstanceFacade.page(any(PaasInstancePageReq.class))).thenReturn(page);

        mvc.perform(post("/internal/v1/data-collector/paas-instance/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":7,\"env\":\"prod\",\"pageNo\":2,\"pageSize\":20}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data.pageNo").value(2))
                .andExpect(jsonPath("$.data.pageSize").value(20))
                .andExpect(jsonPath("$.data.totalCount").value(35))
                .andExpect(jsonPath("$.data.content[0].instanceId").value("cdb-abc"));
    }

    @Test
    public void pagePassesQueryFieldsThrough() throws Exception {
        when(paasInstanceFacade.page(any(PaasInstancePageReq.class))).thenReturn(new PageResponseDto<>());

        mvc.perform(post("/internal/v1/data-collector/paas-instance/page")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":7,\"env\":\"prod\",\"ip\":\"192.0.2.1\",\"port\":3306,\"pageNo\":3,\"pageSize\":50}"))
                .andExpect(status().isOk());

        org.mockito.ArgumentCaptor<PaasInstancePageReq> captor = org.mockito.ArgumentCaptor.forClass(PaasInstancePageReq.class);
        verify(paasInstanceFacade).page(captor.capture());
        PaasInstancePageReq req = captor.getValue();
        org.junit.jupiter.api.Assertions.assertEquals(Long.valueOf(7L), req.getGroupId());
        org.junit.jupiter.api.Assertions.assertEquals("prod", req.getEnv());
        org.junit.jupiter.api.Assertions.assertEquals("192.0.2.1", req.getIp());
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(3306), req.getPort());
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(3), req.getPageNo());
        org.junit.jupiter.api.Assertions.assertEquals(Integer.valueOf(50), req.getPageSize());
    }

    @Test
    public void queryTencentInstanceFlagsSelectedAsWireName() throws Exception {
        TencentPaasInstanceDTO selected = new TencentPaasInstanceDTO();
        selected.setInstanceId("cdb-1");
        selected.setSelected(true);
        PageResponseDto<TencentPaasInstanceDTO> page =
                new PageResponseDto<>(1, 10, 1, Collections.singletonList(selected));
        when(paasInstanceFacade.queryTencentInstance(any(TencentInstancePageReq.class))).thenReturn(page);

        mvc.perform(post("/internal/v1/data-collector/paas-instance/query-tencent-instance")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":1,\"env\":\"uat\",\"type\":\"CDB\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].selected").value(true));
    }

    @Test
    public void saveBatchPassesCreateByAndReturnsList() throws Exception {
        PaasInstanceDTO dto = new PaasInstanceDTO();
        dto.setInstanceId("cdb-9");
        when(paasInstanceFacade.saveBatch(any(PaasInstanceAddReq.class)))
                .thenReturn(BaseRpcResponse.build(Collections.singletonList(dto)));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/save-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":1,\"env\":\"uat\",\"type\":\"CDB\",\"createBy\":\"alice\","
                                + "\"instances\":[{\"instanceId\":\"cdb-9\",\"services\":[\"svc-a\"]}]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].instanceId").value("cdb-9"));

        org.mockito.ArgumentCaptor<PaasInstanceAddReq> captor = org.mockito.ArgumentCaptor.forClass(PaasInstanceAddReq.class);
        verify(paasInstanceFacade).saveBatch(captor.capture());
        org.junit.jupiter.api.Assertions.assertEquals("alice", captor.getValue().getCreateBy());
        org.junit.jupiter.api.Assertions.assertEquals("cdb-9", captor.getValue().getInstances().get(0).getInstanceId());
        org.junit.jupiter.api.Assertions.assertEquals(Collections.singletonList("svc-a"), captor.getValue().getInstances().get(0).getServices());
    }

    @Test
    public void deletePassesIdAndOperator() throws Exception {
        when(paasInstanceFacade.delete(eq(42L), eq("bob"))).thenReturn(BaseRpcResponse.build(true));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"id\":42,\"operator\":\"bob\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
    }

    @Test
    public void listByInstanceIdMapsIdsParameter() throws Exception {
        when(paasInstanceFacade.listByInstanceId(eq("uat"), eq(Arrays.asList("i1", "i2"))))
                .thenReturn(BaseRpcResponse.build(Collections.<PaasInstanceDTO>emptyList()));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/list-by-instance-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"uat\",\"ids\":[\"i1\",\"i2\"]}"))
                .andExpect(status().isOk());
        verify(paasInstanceFacade).listByInstanceId("uat", Arrays.asList("i1", "i2"));
    }

    @Test
    public void listInstanceTypeMapsGroupId() throws Exception {
        when(paasInstanceFacade.listInstanceType("prod", 3L)).thenReturn(BaseRpcResponse.build(Collections.emptyList()));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/list-instance-type")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"prod\",\"groupId\":3}"))
                .andExpect(status().isOk());
        verify(paasInstanceFacade).listInstanceType("prod", 3L);
    }

    @Test
    public void listByInstanceIpListMapsIps() throws Exception {
        when(paasInstanceFacade.listByInstanceIpList(Arrays.asList("192.0.2.1", "192.0.2.2")))
                .thenReturn(BaseRpcResponse.build(Collections.<PaasInstanceDTO>emptyList()));

        mvc.perform(post("/internal/v1/data-collector/paas-instance/list-by-instance-ip-list")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ips\":[\"192.0.2.1\",\"192.0.2.2\"]}"))
                .andExpect(status().isOk());
        verify(paasInstanceFacade).listByInstanceIpList(Arrays.asList("192.0.2.1", "192.0.2.2"));
    }

    @Test
    public void failedRpcResponseBecomesNon200Envelope() throws Exception {
        when(paasMetricFacade.listAllForDashBoard())
                .thenReturn(BaseRpcResponse.fail("500", "boom"));

        mvc.perform(post("/internal/v1/data-collector/paas-metric/list-all-for-dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("500"))
                .andExpect(jsonPath("$.message").value("boom"));
    }

    @Test
    public void businessExceptionFromDelegateBecomesNon200Envelope() throws Exception {
        when(paasMetricFacade.listAllForDashBoard()).thenThrow(
                new io.omnitracing.common.base.exception.BusinessException("500", "db down"));

        mvc.perform(post("/internal/v1/data-collector/paas-metric/list-all-for-dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("500"))
                .andExpect(jsonPath("$.message").value("db down"));
    }

    @Test
    public void listAllForDashboardReturnsMetrics() throws Exception {
        PaasMetricDTO metric = new PaasMetricDTO();
        metric.setMetricName("cpu");
        when(paasMetricFacade.listAllForDashBoard())
                .thenReturn(BaseRpcResponse.build(Collections.singletonList(metric)));

        mvc.perform(post("/internal/v1/data-collector/paas-metric/list-all-for-dashboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"))
                .andExpect(jsonPath("$.data[0].metricName").value("cpu"));
    }

    @Test
    public void relationSaveAcceptsBody() throws Exception {
        when(relationSvrPaasFacade.save(any(io.omnitracing.observation.datacollector.dto.req.RelationSvrPaasSaveReq.class)))
                .thenReturn(BaseRpcResponse.build(true));

        mvc.perform(post("/internal/v1/data-collector/relation-svr-paas/save")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"groupId\":1,\"env\":\"uat\",\"instanceId\":\"i1\",\"services\":[\"svc-a\"],\"createBy\":\"alice\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(true));
    }

    @Test
    public void relationListAllByGroupIdReturnsList() throws Exception {
        when(relationSvrPaasFacade.listAllByGroupId("uat", 1L))
                .thenReturn(BaseRpcResponse.build(Collections.emptyList()));

        mvc.perform(post("/internal/v1/data-collector/relation-svr-paas/list-all-by-group-id")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"uat\",\"groupId\":1}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("200"));
        verify(relationSvrPaasFacade).listAllByGroupId("uat", 1L);
    }

    @Test
    public void relationListAllReturnsList() throws Exception {
        when(relationSvrPaasFacade.listAll("prod")).thenReturn(BaseRpcResponse.build(Collections.emptyList()));

        mvc.perform(post("/internal/v1/data-collector/relation-svr-paas/list-all")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"env\":\"prod\"}"))
                .andExpect(status().isOk());
        verify(relationSvrPaasFacade).listAll("prod");
    }
}
