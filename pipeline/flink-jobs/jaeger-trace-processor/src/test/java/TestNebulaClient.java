import io.omnitracing.flink.jaeger.trace.processor.client.NebulaGraphClient;
import io.omnitracing.flink.jaeger.trace.processor.config.NebulaGraphConfig;
import io.omnitracing.flink.jaeger.trace.processor.utils.ShortHashUtil;
import io.omnitracing.flink.jaeger.trace.processor.model.nebulagraph.ApiEndpointModel;
import org.junit.Before;
import org.junit.Test;

import java.net.UnknownHostException;

/**
 * @date 2026/8/11
 * @description 测试nebula client工具
 */
public class TestNebulaClient {

    private NebulaGraphClient nebulaGraphClient;

    @Before
    public void setUp() throws UnknownHostException {
        NebulaGraphConfig config = new NebulaGraphConfig();
        config.setHost("localhost");
        config.setPort(9669);
        config.setUsername("root");
        config.setPassword("nebula");
        config.setMaxConnections(10);
        config.setSpace("common_dev");
        nebulaGraphClient = NebulaGraphClient.builder()
                .nebulaGraphConfig(config)
                .build();
        nebulaGraphClient.init();
    }

    @Test
    public void insertApiEndpointNode() {
        String serviceName = "order-service";
        String apiPath = "/api/demo/orders/list";
        String namespace = "prod";
        String type = "http";
        String endpointId = String.format("%s::%s::%s::%s", namespace, serviceName, type, apiPath);
        String vid = ShortHashUtil.hash(endpointId);
        ApiEndpointModel model = ApiEndpointModel.builder()
                .vid(vid)
                .endpointId(endpointId)
                .type(type)
                .serviceName(serviceName)
                .attrs("{\"method\":\"GET\",\"url\":\"" + apiPath + "\"}")
                .namespace(namespace)
                .lastRequestTime(System.currentTimeMillis() / 1000)
                .build();

        String nGql = String.format(
                "INSERT VERTEX api_endpoint(endpoint_id, type, service_name, attrs, namespace, lastRequestTime) " +
                        "VALUES \"%s\":(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\", %d);",
                model.getVid(),
                model.getEndpointId(),
                model.getType(),
                model.getServiceName(),
                model.getAttrs().replace("\"", "\\\""),
                model.getNamespace(),
                model.getLastRequestTime()
        );

        System.out.println(nGql);
        nebulaGraphClient.executeNGql(nGql);
    }

    @Test
    public void insertRpcEndpointNode() {
        String serviceName = "invest-company-saas-server";
        String apiPath = "io.omnitracing.demo.OrderFacade/pageTrackList";
        String namespace = "prod";
        String type = "rpc";
        String endpointId = String.format("%s::%s::%s::%s", namespace, serviceName, type, apiPath);
        String vid = ShortHashUtil.hash(endpointId);
        ApiEndpointModel model = ApiEndpointModel.builder()
                .vid(vid)
                .endpointId(endpointId)
                .type(type)
                .serviceName(serviceName)
                .attrs("{\"url\":\"" + apiPath + "\",\"rpc_system\":\"dubbo\"}")
                .namespace(namespace)
                .lastRequestTime(System.currentTimeMillis() / 1000)
                .build();

        String nGql = String.format(
                "INSERT VERTEX api_endpoint(endpoint_id, type, service_name, attrs, namespace, lastRequestTime) " +
                        "VALUES \"%s\":(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\", %d);",
                model.getVid(),
                model.getEndpointId(),
                model.getType(),
                model.getServiceName(),
                model.getAttrs().replace("\"", "\\\""),
                model.getNamespace(),
                model.getLastRequestTime()
        );

        System.out.println(nGql);
        nebulaGraphClient.executeNGql(nGql);
    }

    @Test
    public void insertRpcV2EndpointNode() {
        String serviceName = "organization-auth-server";
        String apiPath = "io.omnitracing.demo.FeatureFlagFacade/isAuthGreyTenant";
        String namespace = "prod";
        String type = "rpc";
        String endpointId = String.format("%s::%s::%s::%s", namespace, serviceName, type, apiPath);
        String vid = ShortHashUtil.hash(endpointId);
        ApiEndpointModel model = ApiEndpointModel.builder()
                .vid(vid)
                .endpointId(endpointId)
                .type(type)
                .serviceName(serviceName)
                .attrs("{\"url\":\"" + apiPath + "\",\"rpc_system\":\"dubbo\"}")
                .namespace(namespace)
                .lastRequestTime(System.currentTimeMillis() / 1000)
                .build();

        String nGql = String.format(
                "INSERT VERTEX api_endpoint(endpoint_id, type, service_name, attrs, namespace, lastRequestTime) " +
                        "VALUES \"%s\":(\"%s\", \"%s\", \"%s\", \"%s\", \"%s\", %d);",
                model.getVid(),
                model.getEndpointId(),
                model.getType(),
                model.getServiceName(),
                model.getAttrs().replace("\"", "\\\""),
                model.getNamespace(),
                model.getLastRequestTime()
        );

        System.out.println(nGql);
        nebulaGraphClient.executeNGql(nGql);
    }


}
