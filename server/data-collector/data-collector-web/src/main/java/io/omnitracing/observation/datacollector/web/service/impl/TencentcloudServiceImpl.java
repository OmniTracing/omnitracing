package io.omnitracing.observation.datacollector.web.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.common.base.exception.BaseExceptionCode;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.common.util.JsonUtils;
import org.springframework.beans.factory.annotation.Value;
import io.omnitracing.observation.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.observation.datacollector.web.common.enums.TencentCloudApiEndpointEnum;
import io.omnitracing.observation.datacollector.web.config.CollectorConfig;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CdbInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CkafkaInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EsInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EtcdInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.GetMonitorDataReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.PgsqlInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.RedisInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.TdsqlInstancesReq;
import io.omnitracing.observation.datacollector.web.service.TencentcloudService;
import io.omnitracing.observation.datacollector.web.util.AssertUtils;
import com.tencentcloudapi.cdb.v20170320.CdbClient;
import com.tencentcloudapi.cdb.v20170320.CdbErrorCode;
import com.tencentcloudapi.cdb.v20170320.models.DescribeDBInstancesRequest;
import com.tencentcloudapi.cdb.v20170320.models.DescribeDBInstancesResponse;
import com.tencentcloudapi.cetcd.v20220325.CetcdClient;
import com.tencentcloudapi.cetcd.v20220325.models.DescribeEtcdInstancesRequest;
import com.tencentcloudapi.cetcd.v20220325.models.DescribeEtcdInstancesResponse;
import com.tencentcloudapi.ckafka.v20190819.CkafkaClient;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeInstancesDetailRequest;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeInstancesDetailResponse;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeRouteRequest;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeRouteResponse;
import com.tencentcloudapi.common.AbstractModel;
import com.tencentcloudapi.common.Credential;
import com.tencentcloudapi.common.exception.TencentCloudSDKException;
import com.tencentcloudapi.common.profile.ClientProfile;
import com.tencentcloudapi.common.profile.HttpProfile;
import com.tencentcloudapi.dbbrain.v20210527.DbbrainClient;
import com.tencentcloudapi.dbbrain.v20210527.models.DescribeUserSqlAdviceRequest;
import com.tencentcloudapi.dbbrain.v20210527.models.DescribeUserSqlAdviceResponse;
import com.tencentcloudapi.dcdb.v20180411.DcdbClient;
import com.tencentcloudapi.dcdb.v20180411.models.DescribeDCDBInstancesRequest;
import com.tencentcloudapi.dcdb.v20180411.models.DescribeDCDBInstancesResponse;
import com.tencentcloudapi.es.v20180416.EsClient;
import com.tencentcloudapi.monitor.v20180724.MonitorClient;
import com.tencentcloudapi.monitor.v20180724.models.Dimension;
import com.tencentcloudapi.monitor.v20180724.models.GetMonitorDataRequest;
import com.tencentcloudapi.monitor.v20180724.models.GetMonitorDataResponse;
import com.tencentcloudapi.monitor.v20180724.models.Instance;
import com.tencentcloudapi.postgres.v20170312.PostgresClient;
import com.tencentcloudapi.postgres.v20170312.models.Filter;
import com.tencentcloudapi.redis.v20180412.RedisClient;
import com.tencentcloudapi.redis.v20180412.models.DescribeInstancesRequest;
import com.tencentcloudapi.redis.v20180412.models.DescribeInstancesResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.collections4.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * @create 2024/11/26 17:14
 */
@Service
@Slf4j
public class TencentcloudServiceImpl implements TencentcloudService {


    @Autowired
    private CollectorConfig collectorConfig;

    @Value("${tencentcloud.proxy.host:}")
    private String proxyHost;

    @Value("${tencentcloud.proxy.port:0}")
    private int proxyPort;

    @Override
    public DescribeUserSqlAdviceResponse getSqlAdvice(SqlAdviceReqDTO sqlAdviceReqDTO) {
        if (sqlAdviceReqDTO == null || StringUtils.isBlank(sqlAdviceReqDTO.getInstanceId())
                || StringUtils.isBlank(sqlAdviceReqDTO.getSql())
                || StringUtils.isBlank(sqlAdviceReqDTO.getInstanceId())
                || StringUtils.isBlank(sqlAdviceReqDTO.getSchema())) {
            log.warn("sqlAdviceReqDTO query param invalid");
            return null;
        }
        try {
            Credential cred = new Credential(collectorConfig.getTencentCloudApiSecretId(), collectorConfig.getTencentCloudApiSecretKey());
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint(String.format("%s.%s", collectorConfig.getDbBrainName(), collectorConfig.getInnerTencentCloudApiAddress()));
            this.applyProxy(httpProfile);
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);

            //代理配置
            DbbrainClient dbbrainClient = new DbbrainClient(cred, sqlAdviceReqDTO.getRegion(), clientProfile);
            DescribeUserSqlAdviceRequest request = new DescribeUserSqlAdviceRequest();
            request.setInstanceId(sqlAdviceReqDTO.getInstanceId());
            request.setSchema(sqlAdviceReqDTO.getSchema());
            request.setSqlText(sqlAdviceReqDTO.getSql());
            log.info("sqlAdvice request:{}", JSON.toJSONString(request));
            DescribeUserSqlAdviceResponse response = dbbrainClient.DescribeUserSqlAdvice(request);
            log.info("sqlAdvice response:{}", JSON.toJSONString(response));
            return response;
        } catch (Exception e) {
            log.error("TencentCloudFacade invoke error:", e);
        }
        return null;
    }

    @Override
    public DescribeDBInstancesResponse listCdbInstances(String secretId, String secretKey, CdbInstancesReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "cdb", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        CdbClient client = new CdbClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        DescribeDBInstancesRequest request = new DescribeDBInstancesRequest();
        // 实例类型，可取值：1 - 主实例，2 - 灾备实例，3 - 只读实例。
        request.setInstanceTypes(new Long[]{1L});
        // 实例状态，可取值： 0 - 创建中、 1 - 运行中、 4 - 正在进行隔离操作、 5 - 已隔离（可在回收站恢复开机）

        List<String> instanceIds = req.getInstanceIds();
        if (CollectionUtils.isNotEmpty(instanceIds)) {
            request.setInstanceIds(instanceIds.toArray(new String[0]));
        }
        if (StringUtils.isNotBlank(req.getIp())) {
            request.setVips(new String[]{req.getIp()});
        }
        // 偏移量，默认值为 0。
        request.setOffset(req.getLimitStart());
        // 单次请求返回的数量，默认值为 20，最大值为 2000。
        request.setLimit(req.getPageSize().longValue());
        try {
            // 返回的resp是一个DescribeDBInstancesResponse的实例，与请求对象对应
            DescribeDBInstancesResponse resp = client.DescribeDBInstances(request);
            // 输出json格式的字符串回包
            log.info("listCdbInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listCdbInstances error, req={} ", JsonUtils.toString(req), e);
//            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
        return null;
    }

    @Override
    public com.tencentcloudapi.postgres.v20170312.models.DescribeDBInstancesResponse listPgsqlInstances(
            String secretId, String secretKey, PgsqlInstancesReq req, String endpoint) {
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "postgres", endpoint));
        this.applyProxy(httpProfile);
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        PostgresClient client = createPgsqlClient(cred, req.getRegion(), clientProfile);
        com.tencentcloudapi.postgres.v20170312.models.DescribeDBInstancesRequest request =
                new com.tencentcloudapi.postgres.v20170312.models.DescribeDBInstancesRequest();
        request.setLimit(req.getPageSize().longValue());
        request.setOffset(req.getLimitStart());
        List<Filter> filters = new ArrayList<>();
        if (CollectionUtils.isNotEmpty(req.getInstanceIds())) {
            Filter filter = new Filter();
            filter.setName("db-instance-id");
            filter.setValues(req.getInstanceIds().toArray(new String[0]));
            filters.add(filter);
        }
        if (StringUtils.isNotBlank(req.getIp())) {
            Filter filter = new Filter();
            filter.setName("db-private-ip");
            filter.setValues(new String[]{req.getIp()});
            filters.add(filter);
        }
        request.setFilters(filters.toArray(new Filter[0]));
        try {
            return client.DescribeDBInstances(request);
        } catch (TencentCloudSDKException e) {
            log.error("listPgsqlInstances error, req={}", JsonUtils.toString(req), e);
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
    }

    PostgresClient createPgsqlClient(Credential credential, String region, ClientProfile clientProfile) {
        return new PostgresClient(credential, region, clientProfile);
    }

    @Override
    public DescribeDCDBInstancesResponse listTdsqlInstances(String secretId, String secretKey, TdsqlInstancesReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "dcdb", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        // 实例化要请求产品的client对象,clientProfile是可选的
        DcdbClient client = new DcdbClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        DescribeDCDBInstancesRequest request = new DescribeDCDBInstancesRequest();
        List<String> instanceIds = req.getInstanceIds();
        if (CollectionUtils.isNotEmpty(instanceIds)) {
            request.setInstanceIds(instanceIds.toArray(new String[0]));
        }
        if (StringUtils.isNotBlank(req.getIp())) {
            request.setSearchName("vip");
            request.setSearchKey(req.getIp());
        }
        // 偏移量，默认值为 0。
        request.setOffset(req.getLimitStart());
        // 单次请求返回的数量，默认值为 20，最大值为 2000。
        request.setLimit(req.getPageSize().longValue());
        try {
            // 返回的resp是一个DescribeDCDBInstancesResponse的实例，与请求对象对应
            DescribeDCDBInstancesResponse resp = client.DescribeDCDBInstances(request);
            // 输出json格式的字符串回包
            log.info("listTdsqlInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listTdsqlInstances error, req={} ", JsonUtils.toString(req), e);
//            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
        return null;
    }

    @Override
    public DescribeInstancesResponse listReidsInstances(String secretId, String secretKey, RedisInstancesReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "redis", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        // 实例化要请求产品的client对象,clientProfile是可选的
        RedisClient client = new RedisClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        DescribeInstancesRequest request = new DescribeInstancesRequest();
//             实例类型，可取值：1 - 主实例，2 - 灾备实例，3 - 只读实例。
//            request.setInstanceTypes(new Long[]{1L});
        // 实例状态。 - 0：待初始化。 - 1：流程中。 - 2：运行中。 - -2：已隔离。 - -3：待删除。 示例值：1
//            request.setStatus(new Long[]{1L});
        List<String> instanceIds = req.getInstanceIds();
        if (CollectionUtils.isNotEmpty(instanceIds)) {
            request.setInstanceIds(instanceIds.toArray(new String[0]));
        }
        if(StringUtils.isNotBlank(req.getIp())){
            request.setSearchKeys(new String[]{req.getIp()});
        }
        // 偏移量，默认值为 0。
        request.setOffset(req.getLimitStart());
        // 单次请求返回的数量，默认值为 20，最大值为 2000。
        request.setLimit(req.getPageSize().longValue());
        try {
            // 返回的resp是一个DescribeInstancesResponse的实例，与请求对象对应
            DescribeInstancesResponse resp = client.DescribeInstances(request);
            // 输出json格式的字符串回包
            log.info("listReidsInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listReidsInstances error, req={} ", JsonUtils.toString(req), e);
//            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
        return null;
    }

    @Override
    public com.tencentcloudapi.es.v20180416.models.DescribeInstancesResponse listEsInstances(String secretId, String secretKey, EsInstancesReq req, String endpoint) {
        try {
            // 实例化一个认证对象，入参需要传入 SecretId 和 SecretKey
            Credential cred = new Credential(secretId, secretKey);
            // 实例化一个http选项，可选的，没有特殊需求可以跳过
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint(String.format("%s.%s", "es", endpoint));
            this.applyProxy(httpProfile);
            // 实例化一个client选项，可选的，没有特殊需求可以跳过
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);
            // 实例化要请求产品的client对象,clientProfile是可选的
            EsClient client = new EsClient(cred, req.getRegion(), clientProfile);
            // 实例化一个请求对象,每个接口都会对应一个request对象
            com.tencentcloudapi.es.v20180416.models.DescribeInstancesRequest request = new com.tencentcloudapi.es.v20180416.models.DescribeInstancesRequest();
            if(StringUtils.isNotBlank(req.getIp())){
                request.setIpList(new String[]{req.getIp()});
            }
            // 返回的resp是一个DescribeInstancesResponse的实例，与请求对象对应
            com.tencentcloudapi.es.v20180416.models.DescribeInstancesResponse resp = client.DescribeInstances(request);
            // 输出json格式的字符串回包
            log.info("listEsInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listEsInstances error, req={} ", JsonUtils.toString(req), e);
        }
        return null;
    }

    @Override
    public DescribeEtcdInstancesResponse listEtcdInstances(String secretId, String secretKey, EtcdInstancesReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "cetcd", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        // 实例化要请求产品的client对象,clientProfile是可选的
        CetcdClient client = new CetcdClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        DescribeEtcdInstancesRequest request = new DescribeEtcdInstancesRequest();
        List<String> instanceIds = req.getInstanceIds();
        if (CollectionUtils.isNotEmpty(instanceIds)) {
            request.setInstanceIds(instanceIds.toArray(new String[0]));
        }
        // 偏移量，默认值为 0。
        request.setOffset(req.getLimitStart());
        // 单次请求返回的数量，默认值为 20，最大值为 100。
        request.setLimit(req.getPageSize().longValue());
        try {
            // 返回的resp是一个DescribeEtcdInstancesResponse的实例，与请求对象对应
            DescribeEtcdInstancesResponse resp = client.DescribeEtcdInstances(request);
            // 输出json格式的字符串回包
            log.info("listEtcdInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listEtcdInstances error, req={} ", JsonUtils.toString(req), e);
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
    }

    @Override
    public DescribeInstancesDetailResponse listCkafkaInstances(String secretId, String secretKey, CkafkaInstancesReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "ckafka", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        // 实例化要请求产品的client对象,clientProfile是可选的
        CkafkaClient client = new CkafkaClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        DescribeInstancesDetailRequest request = new DescribeInstancesDetailRequest();
        String instanceId = req.getInstanceId();
        if (StringUtils.isNotBlank(instanceId)) {
            request.setInstanceId(instanceId);
        }
        // 偏移量，默认值为 0。
        request.setOffset(req.getLimitStart());
        // 单次请求返回的数量，默认值为 10，最大值为 100。
        request.setLimit(req.getPageSize().longValue());
        try {
            // 返回的resp是一个DescribeTypeInstancesResponse的实例，与请求对象对应
            DescribeInstancesDetailResponse resp = client.DescribeInstancesDetail(request);
            // 输出json格式的字符串回包
            log.info("listCkafkaInstances resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            log.error("listCkafkaInstances error, req={} ", JsonUtils.toString(req), e);
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
    }

    @Override
    public DescribeInstancesDetailResponse listCkafkaBrokers(String secretId, String secretKey, CkafkaInstancesReq req, String endpoint) {
        try {
            // 密钥信息从环境变量读取，需要提前在环境变量中设置 TENCENTCLOUD_SECRET_ID 和 TENCENTCLOUD_SECRET_KEY
            // 使用环境变量方式可以避免密钥硬编码在代码中，提高安全性
            // 生产环境建议使用更安全的密钥管理方案，如密钥管理系统(KMS)、容器密钥注入等
            // 生产环境建议使用密钥管理系统(KMS)或容器密钥注入
            Credential cred = new Credential(secretId, secretKey);
            // 使用临时密钥示例
            // Credential cred = new Credential("SecretId", "SecretKey", "Token");
            // 实例化一个http选项，可选的，没有特殊需求可以跳过
            // 实例化一个http选项，可选的，没有特殊需求可以跳过
            HttpProfile httpProfile = new HttpProfile();
            httpProfile.setEndpoint(String.format("%s.%s", "ckafka", endpoint));
            this.applyProxy(httpProfile);
            // 实例化一个client选项，可选的，没有特殊需求可以跳过
            ClientProfile clientProfile = new ClientProfile();
            clientProfile.setHttpProfile(httpProfile);
            // 实例化要请求产品的client对象,clientProfile是可选的
            CkafkaClient client = new CkafkaClient(cred, req.getRegion(), clientProfile);
            // 实例化一个请求对象,每个接口都会对应一个request对象
            DescribeRouteRequest request = new DescribeRouteRequest();
            request.setInstanceId(req.getInstanceId());
            // 返回的resp是一个DescribeRouteResponse的实例，与请求对象对应
            DescribeRouteResponse resp = client.DescribeRoute(request);
            // 输出json格式的字符串回包
            log.info("listCkafkaBrokers resp is {}", AbstractModel.toJsonString(resp));
        } catch (TencentCloudSDKException e) {
            log.error("listCkafkaBrokers error, req={} ", JsonUtils.toString(req), e);
        }
        return null;
    }

    @Override
    public GetMonitorDataResponse getMonitorData(String secretId, String secretKey, GetMonitorDataReq req, String endpoint) {
        // 秘钥信息校验
        checkSecret(secretId, secretKey);
        Credential cred = new Credential(secretId, secretKey);
        // 实例化一个http选项，可选的，没有特殊需求可以跳过
        HttpProfile httpProfile = new HttpProfile();
        httpProfile.setEndpoint(String.format("%s.%s", "monitor", endpoint));
        this.applyProxy(httpProfile);
        // 实例化一个client选项，可选的，没有特殊需求可以跳过
        ClientProfile clientProfile = new ClientProfile();
        clientProfile.setHttpProfile(httpProfile);
        // 实例化要请求产品的client对象,clientProfile是可选的
        MonitorClient client = createMonitorClient(cred, req.getRegion(), clientProfile);
        // 实例化一个请求对象,每个接口都会对应一个request对象
        GetMonitorDataRequest request = new GetMonitorDataRequest();
        List<List<Dimension>> dimensions = req.getDimensions();
        if (CollectionUtils.isEmpty(dimensions)) {
            return null;
        }
        request.setNamespace(req.getNamespace());
        request.setMetricName(req.getMetricName());
        request.setPeriod(req.getPeriod());
        request.setStartTime(req.getStartTime());
        request.setEndTime(req.getEndTime());
        // 实例信息
        List<Instance> instances = new ArrayList<>();
        for (List<Dimension> dimension : dimensions) {
            if (CollectionUtils.isEmpty(dimension)) {
                continue;
            }
            Instance instance = new Instance();
            instance.setDimensions(dimension.toArray(new Dimension[0]));
            instances.add(instance);
        }
        request.setInstances(instances.toArray(new Instance[dimensions.size()]));
        boolean pgsql = "QCE/POSTGRES".equals(req.getNamespace());
        try {
            // 返回的resp是一个GetMonitorDataResponse的实例，与请求对象对应
            GetMonitorDataResponse resp = client.GetMonitorData(request);
            // 输出json格式的字符串回包
            log.info("GetMonitorData resp is {}", AbstractModel.toJsonString(resp));
            return resp;
        } catch (TencentCloudSDKException e) {
            if (pgsql) {
                BusinessException failure = new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
                failure.initCause(e);
                throw failure;
            }
            log.warn("getMonitorData TencentCloudSDKException error, req={} ", JsonUtils.toString(req), e);
            // 如果参数错误，返回null
            if (e.getMessage().contains(CdbErrorCode.INVALIDPARAMETERVALUE.getValue())) {
                return null;
            }
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        } catch (RuntimeException e) {
            if (pgsql) {
                throw e;
            }
            log.warn("getMonitorData Exception error, req={} ", JsonUtils.toString(req), e);
            throw new BusinessException(BaseExceptionCode.SERVER_BUSY.getCode(), e.getMessage());
        }
    }

    MonitorClient createMonitorClient(Credential credential, String region, ClientProfile clientProfile) {
        return new MonitorClient(credential, region, clientProfile);
    }

    @Override
    public String getEndpoint(String secretId, String secretKey) {
        if (collectorConfig.isEnableInternal()) {
            return TencentCloudApiEndpointEnum.INTERNAL.getCode();
        }
        String endpoint = TencentCloudApiEndpointEnum.INTERNAL.getCode();
        try {
            CdbInstancesReq req = new CdbInstancesReq();
            req.setRegion(collectorConfig.getDefaultRegion());
            listCdbInstances(secretId, secretKey, req, endpoint);
        } catch (Exception e) {
            log.error("getEndpoint error", e);
            if (e.getMessage().contains("not authorized")) {
                endpoint = TencentCloudApiEndpointEnum.PUBLIC.getCode();
            } else {
                throw e;
            }
        }
        return endpoint;
    }

    /**
     * 校验秘钥信息
     *
     * @param secretId
     * @param secretKey
     */
    private static void checkSecret(String secretId, String secretKey) {
        AssertUtils.isNotBlank(secretId, "秘钥ID不能为空");
        AssertUtils.isNotBlank(secretKey, "秘钥不能为空");
    }

    /**
     * 配置 HTTP 代理
     */
    private void applyProxy(HttpProfile httpProfile) {
        if (StringUtils.isNotBlank(proxyHost) && proxyPort > 0) {
            httpProfile.setProxyHost(proxyHost);
            httpProfile.setProxyPort(proxyPort);
        }
    }
}
