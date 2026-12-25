/*
 * Copyright 2026 The OmniTracing Authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.omnitracing.alerthub.client.datacollector;

import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.client.datacollector.dto.PageResponseDto;
import io.omnitracing.alerthub.client.datacollector.dto.PaasAppKeyDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasInstanceTypeInfoDTO;
import io.omnitracing.alerthub.client.datacollector.dto.PaasMetricDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RegionDTO;
import io.omnitracing.alerthub.client.datacollector.dto.RelationSvrPaasDTO;
import io.omnitracing.alerthub.client.datacollector.dto.TencentPaasInstanceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.UserSqlAdviceDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyPageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasAppKeyUpdateReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceAddReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstancePageReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.PaasInstanceUpdateReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.RelationSvrPaasSaveReq;
import io.omnitracing.alerthub.client.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.alerthub.client.datacollector.dto.req.TencentInstancePageReq;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.Data;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * HTTP client for data-collector's internal API ({@code /internal/v1/data-collector/**}).
 *
 * <p>Replaces the five Dubbo {@code *Facade} references (PaasInstanceFacade 10 methods,
 * PaasAppKeyFacade 4, RelationSvrPaasFacade 3, PaasMetricFacade 1, TencentCloudApiFacade 1).
 * One method per former facade method, same inputs and outputs; only the transport changed.
 *
 * <p>Error contract: every failure — transport error, non-2xx, or an envelope whose
 * {@code code} is not {@code "200"} — surfaces as {@link IOException}. Call sites wrap it in
 * their existing error handling ({@code BusinessException}/{@code RuntimeException}).
 */
@Component
public class DataCollectorClient {

    static final String SUCCESS_CODE = "200";
    static final String BASE_PATH = "/internal/v1/data-collector";

    @Value("${data-collector.base-url:http://data-collector:8080}")
    private String baseUrl;

    @Value("${data-collector.read-timeout-ms:10000}")
    private int readTimeoutMs;

    // ------------------------------------------------------------ PaasInstanceFacade

    /** Was {@code PaasInstanceFacade#saveBatch}. */
    public List<PaasInstanceDTO> saveBatch(PaasInstanceAddReq req) throws IOException {
        return call("/paas-instance/save-batch", req, instanceListType());
    }

    /** Was {@code PaasInstanceFacade#update}. */
    public PaasInstanceDTO update(PaasInstanceUpdateReq req) throws IOException {
        return call("/paas-instance/update", req, new TypeReference<Envelope<PaasInstanceDTO>>() { });
    }

    /** Was {@code PaasInstanceFacade#delete}. */
    public Boolean delete(Long id, String operator) throws IOException {
        return call("/paas-instance/delete", deleteBody(id, operator), new TypeReference<Envelope<Boolean>>() { });
    }

    /** Was {@code PaasInstanceFacade#page}. Never null on success. */
    public PageResponseDto<PaasInstanceDTO> page(PaasInstancePageReq req) throws IOException {
        PageResponseDto<PaasInstanceDTO> resp = call("/paas-instance/page", req,
                new TypeReference<Envelope<PageResponseDto<PaasInstanceDTO>>>() { });
        return resp == null ? new PageResponseDto<>() : resp;
    }

    /** Was {@code PaasInstanceFacade#listByInstanceId}. */
    public List<PaasInstanceDTO> listByInstanceId(String env, List<String> instanceIds) throws IOException {
        Map<String, Object> body = new HashMap<>();
        body.put("env", env);
        body.put("ids", instanceIds);
        return call("/paas-instance/list-by-instance-id", body, instanceListType());
    }

    /** Was {@code PaasInstanceFacade#listRegion}. */
    public List<RegionDTO> listRegion() throws IOException {
        return call("/paas-instance/list-region", Collections.emptyMap(), regionListType());
    }

    /** Was {@code PaasInstanceFacade#queryTencentInstance}. Never null on success. */
    public PageResponseDto<TencentPaasInstanceDTO> queryTencentInstance(TencentInstancePageReq req) throws IOException {
        PageResponseDto<TencentPaasInstanceDTO> resp = call("/paas-instance/query-tencent-instance", req,
                new TypeReference<Envelope<PageResponseDto<TencentPaasInstanceDTO>>>() { });
        return resp == null ? new PageResponseDto<>() : resp;
    }

    /** Was {@code PaasInstanceFacade#listInstanceType}. */
    public List<PaasInstanceTypeInfoDTO> listInstanceType(String env, Long groupId) throws IOException {
        Map<String, Object> body = new HashMap<>();
        body.put("env", env);
        body.put("groupId", groupId);
        return call("/paas-instance/list-instance-type", body, instanceTypeListType());
    }

    /** Was {@code PaasInstanceFacade#listByInstanceIpList(List)}. */
    public List<PaasInstanceDTO> listByInstanceIpList(List<String> ips) throws IOException {
        return call("/paas-instance/list-by-instance-ip-list", Collections.singletonMap("ips", ips),
                instanceListType());
    }

    /** Was {@code PaasInstanceFacade#listByEnv}. */
    public List<PaasInstanceDTO> listByEnv(String env) throws IOException {
        return call("/paas-instance/list-by-env", Collections.singletonMap("env", env),
                instanceListType());
    }

    // ------------------------------------------------------------ PaasAppKeyFacade

    /** Was {@code PaasAppKeyFacade#add}. */
    public PaasAppKeyDTO addAppKey(PaasAppKeyAddReq req) throws IOException {
        return call("/paas-app-key/add", req, new TypeReference<Envelope<PaasAppKeyDTO>>() { });
    }

    /** Was {@code PaasAppKeyFacade#update}. */
    public PaasAppKeyDTO updateAppKey(PaasAppKeyUpdateReq req) throws IOException {
        return call("/paas-app-key/update", req, new TypeReference<Envelope<PaasAppKeyDTO>>() { });
    }

    /** Was {@code PaasAppKeyFacade#delete}. */
    public Boolean deleteAppKey(Long id, String operator) throws IOException {
        return call("/paas-app-key/delete", deleteBody(id, operator), new TypeReference<Envelope<Boolean>>() { });
    }

    /** Was {@code PaasAppKeyFacade#page}. Never null on success. */
    public PageResponseDto<PaasAppKeyDTO> pageAppKey(PaasAppKeyPageReq req) throws IOException {
        PageResponseDto<PaasAppKeyDTO> resp = call("/paas-app-key/page", req,
                new TypeReference<Envelope<PageResponseDto<PaasAppKeyDTO>>>() { });
        return resp == null ? new PageResponseDto<>() : resp;
    }

    // ------------------------------------------------------------ RelationSvrPaasFacade

    /** Was {@code RelationSvrPaasFacade#save}. */
    public Boolean saveRelation(RelationSvrPaasSaveReq req) throws IOException {
        return call("/relation-svr-paas/save", req, new TypeReference<Envelope<Boolean>>() { });
    }

    /** Was {@code RelationSvrPaasFacade#listAllByGroupId}. */
    public List<RelationSvrPaasDTO> listRelationByGroupId(String env, Long groupId) throws IOException {
        Map<String, Object> body = new HashMap<>();
        body.put("env", env);
        body.put("groupId", groupId);
        return call("/relation-svr-paas/list-all-by-group-id", body, relationListType());
    }

    /** Was {@code RelationSvrPaasFacade#listAll}. */
    public List<RelationSvrPaasDTO> listRelationAll(String env) throws IOException {
        return call("/relation-svr-paas/list-all", Collections.singletonMap("env", env),
                relationListType());
    }

    // ------------------------------------------------------------ PaasMetricFacade

    /** Was {@code PaasMetricFacade#listAllForDashBoard}. */
    public List<PaasMetricDTO> listAllMetricForDashBoard() throws IOException {
        return call("/paas-metric/list-all-for-dashboard", Collections.emptyMap(), metricListType());
    }

    // ------------------------------------------------------------ TencentCloudApiFacade

    /** Was {@code TencentCloudApiFacade#getSqlAdvice}. */
    public UserSqlAdviceDTO getSqlAdvice(SqlAdviceReqDTO req) throws IOException {
        return call("/tencent-cloud-api/sql-advice", req, new TypeReference<Envelope<UserSqlAdviceDTO>>() { });
    }

    // ------------------------------------------------------------ transport

    private static Map<String, Object> deleteBody(Long id, String operator) {
        Map<String, Object> body = new HashMap<>();
        body.put("id", id);
        body.put("operator", operator);
        return body;
    }

    private static TypeReference<Envelope<List<PaasInstanceDTO>>> instanceListType() {
        return new TypeReference<Envelope<List<PaasInstanceDTO>>>() { };
    }

    private static TypeReference<Envelope<List<RegionDTO>>> regionListType() {
        return new TypeReference<Envelope<List<RegionDTO>>>() { };
    }

    private static TypeReference<Envelope<List<PaasInstanceTypeInfoDTO>>> instanceTypeListType() {
        return new TypeReference<Envelope<List<PaasInstanceTypeInfoDTO>>>() { };
    }

    private static TypeReference<Envelope<List<RelationSvrPaasDTO>>> relationListType() {
        return new TypeReference<Envelope<List<RelationSvrPaasDTO>>>() { };
    }

    private static TypeReference<Envelope<List<PaasMetricDTO>>> metricListType() {
        return new TypeReference<Envelope<List<PaasMetricDTO>>>() { };
    }

    private <T> T call(String path, Object body, TypeReference<Envelope<T>> type) throws IOException {
        String text = HttpFluentUtil.post(baseUrl + BASE_PATH + path)
                .readTimeout(readTimeoutMs)
                .bodyJson(JsonUtils.toString(body))
                .asString();
        return unwrap(path, text, type);
    }

    /** Package-private for tests: envelope handling is the part most likely to drift. */
    static <T> T unwrap(String path, String text, TypeReference<Envelope<T>> type) throws IOException {
        Envelope<T> env;
        try {
            env = JsonUtils.toObject(text, type);
        } catch (RuntimeException e) {
            throw new IOException("data-collector " + path + " returned unparseable body", e);
        }
        if (env == null) {
            throw new IOException("data-collector " + path + " returned empty body");
        }
        if (!SUCCESS_CODE.equals(env.getCode())) {
            throw new IOException("data-collector " + path + " failed: code=" + env.getCode()
                    + ", message=" + env.getMessage());
        }
        return env.getData();
    }

    /** data-collector's {@code BaseResponse}: {@code {code:"200", message, data}}. */
    @Data
    static class Envelope<T> {
        private String code;
        private String message;
        private T data;
    }
}
