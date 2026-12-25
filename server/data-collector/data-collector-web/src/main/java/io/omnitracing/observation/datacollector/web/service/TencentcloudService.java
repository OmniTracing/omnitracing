package io.omnitracing.observation.datacollector.web.service;

import io.omnitracing.observation.datacollector.dto.req.SqlAdviceReqDTO;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CdbInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EsInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.EtcdInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CkafkaInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.GetMonitorDataReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.PgsqlInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.RedisInstancesReq;
import io.omnitracing.observation.datacollector.web.dto.tencentcloud.TdsqlInstancesReq;
import com.tencentcloudapi.cdb.v20170320.models.DescribeDBInstancesResponse;
import com.tencentcloudapi.ckafka.v20190819.models.DescribeInstancesDetailResponse;
import com.tencentcloudapi.dbbrain.v20210527.models.DescribeUserSqlAdviceResponse;
import com.tencentcloudapi.dcdb.v20180411.models.DescribeDCDBInstancesResponse;
import com.tencentcloudapi.monitor.v20180724.models.GetMonitorDataResponse;
import com.tencentcloudapi.redis.v20180412.models.DescribeInstancesResponse;
import com.tencentcloudapi.cetcd.v20220325.models.DescribeEtcdInstancesResponse;

/**
 * 腾讯云相关
 *
 * @create 2024/11/26 17:11
 */
public interface TencentcloudService {

    /**
     * sql优化建议对接
     *
     * @param sqlAdviceReqDTO
     * @return
     */
    DescribeUserSqlAdviceResponse getSqlAdvice(SqlAdviceReqDTO sqlAdviceReqDTO);

    /**
     * 获取CDB实例列表
     *
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    DescribeDBInstancesResponse listCdbInstances(String secretId, String secretKey, CdbInstancesReq req, String endpoint);

    /**
     * 获取PostgreSQL实例列表
     */
    com.tencentcloudapi.postgres.v20170312.models.DescribeDBInstancesResponse listPgsqlInstances(
            String secretId, String secretKey, PgsqlInstancesReq req, String endpoint);

    /**
     * 获取tdsql实例监控信息
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    DescribeDCDBInstancesResponse listTdsqlInstances(String secretId, String secretKey, TdsqlInstancesReq req, String endpoint);

    /**
     * 获取redis实例列表
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    DescribeInstancesResponse listReidsInstances(String secretId, String secretKey, RedisInstancesReq req, String endpoint);


    /**
     * 获取ES实例列表
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    com.tencentcloudapi.es.v20180416.models.DescribeInstancesResponse listEsInstances(String secretId, String secretKey, EsInstancesReq req, String endpoint);

    /**
     * 获取ETCD实例列表
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    DescribeEtcdInstancesResponse listEtcdInstances(String secretId, String secretKey, EtcdInstancesReq req, String endpoint);

    /**
     * 获取CKafka实例列表
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    DescribeInstancesDetailResponse listCkafkaInstances(String secretId, String secretKey, CkafkaInstancesReq req, String endpoint);

    /**
     * 获取CKafka实例Broker列表
     * @param secretId
     * @param secretKey
     * @param req
     * @param endpoint
     * @return
     */
    DescribeInstancesDetailResponse listCkafkaBrokers(String secretId, String secretKey, CkafkaInstancesReq req, String endpoint);

    /**
     * 获取指标监控数据
     * @param secretId
     * @param secretKey
     * @param req
     * @return
     */
    GetMonitorDataResponse getMonitorData(String secretId, String secretKey, GetMonitorDataReq req, String endpoint);

    /**
     * 获取秘钥是否使用内部域名
     * @param secretId
     * @param secretKey
     * @return
     */
    String getEndpoint(String secretId, String secretKey);
}
