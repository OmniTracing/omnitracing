//package test;
//
//import com.dangdang.ddframe.job.api.ShardingContext;
//import io.omnitracing.observation.datacollector.web.Bootstrap;
//import io.omnitracing.observation.datacollector.web.dto.tencentcloud.CdbInstancesReq;
//import io.omnitracing.observation.datacollector.web.dto.tencentcloud.GetMonitorDataReq;
//import io.omnitracing.observation.datacollector.web.dto.tencentcloud.RedisInstancesReq;
//import io.omnitracing.observation.datacollector.web.dto.tencentcloud.TdsqlInstancesReq;
//import io.omnitracing.observation.datacollector.web.job.PaasMetricDataPullJob;
//import io.omnitracing.observation.datacollector.web.service.TencentcloudService;
//import com.tencentcloudapi.cdb.v20170320.models.DescribeDBInstancesResponse;
//import com.tencentcloudapi.dcdb.v20180411.models.DescribeDCDBInstancesResponse;
//import com.tencentcloudapi.monitor.v20180724.models.GetMonitorDataResponse;
//import com.tencentcloudapi.redis.v20180412.models.DescribeInstancesResponse;
//import org.junit.Before;
//import org.junit.FixMethodOrder;
//import org.junit.Test;
//import org.junit.runner.RunWith;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;
//
//import java.util.ArrayList;
//
///**
// * @create 2024/12/9 15:16
// */
//@FixMethodOrder
//@RunWith(SpringJUnit4ClassRunner.class)
//@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
//public class TencentcloudServiceTest {
//
//    @Autowired
//    private TencentcloudService tencentcloudService;
//
//    @Autowired
//    private PaasMetricDataPullJob paasMetricDataPullJob;
//
//    private String secretId;
//    private String secretKey;
//
//    @Before
//    public void init() {
//
//    }
//
//    @Test
//    public void listCdbInstances() {
//        CdbInstancesReq req = new CdbInstancesReq();
//        req.setRegion("ap-shenzhen");
//        DescribeDBInstancesResponse response = tencentcloudService.listCdbInstances(secretId, secretKey, req);
//        System.out.println(response);
//        // sample response removed for open-source distribution
//    }
//
//    @Test
//    public void listReidsInstances() {
//        RedisInstancesReq req = new RedisInstancesReq();
//        req.setRegion("ap-shenzhen");
//        DescribeInstancesResponse response = tencentcloudService.listReidsInstances(secretId, secretKey, req);
//        System.out.println(response);
//    }
//
//    @Test
//    public void listTdsqlInstances() {
//        TdsqlInstancesReq req = new TdsqlInstancesReq();
//        req.setRegion("ap-shenzhen");
//        DescribeDCDBInstancesResponse response = tencentcloudService.listTdsqlInstances(secretId, secretKey, req);
//        System.out.println(response);
//    }
//
//    @Test
//    public void getMonitorData() {
//        GetMonitorDataReq req = new GetMonitorDataReq();
//        req.setRegion("ap-shenzhen");
//        ArrayList<GetMonitorDataReq.InstanceInfo> instances = new ArrayList<>();
//        instances.add(new GetMonitorDataReq.InstanceInfo("InstanceId", "cdb-mj3pcgax"));
//        instances.add(new GetMonitorDataReq.InstanceInfo("InstanceId", "cdb-38usakgx"));
//        req.setInstances(instances);
//        req.setNamespace("QCE/CDB");
//        req.setMetricName("CpuUseRate");
//        GetMonitorDataResponse response = tencentcloudService.getMonitorData(secretId, secretKey, req);
//        System.out.println(response);
//    }
//
//    @Test
//    public void pullMetricData() {
////        GetMonitorDataReq req = new GetMonitorDataReq();
////        req.setRegion("ap-shenzhen");
////        ArrayList<GetMonitorDataReq.InstanceInfo> instances = new ArrayList<>();
////        instances.add(new GetMonitorDataReq.InstanceInfo("InstanceId", "cdb-mj3pcgax"));
////        instances.add(new GetMonitorDataReq.InstanceInfo("InstanceId", "cdb-38usakgx"));
////        req.setInstances(instances);
////        req.setNamespace("QCE/CDB");
////        req.setMetricName("CpuUseRate");
////        GetMonitorDataResponse response = tencentcloudService.getMonitorData(secretId, secretKey, req);
////        System.out.println(response);
//
//        paasMetricDataPullJob.execute(new ShardingContext(null, 1));
//    }
//}
