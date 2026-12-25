package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.handler.context.DefaultExchangeContext;
import io.omnitracing.alerthub.handler.context.ExchangeContext;
import io.omnitracing.alerthub.handler.context.ExchangeContextFactory;
import io.omnitracing.alerthub.service.AlertIntegrationService;
import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @create 2023/12/29 11:13
 * @description 测试反派流程
 */
@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class TestDispatchHandler {

    @Autowired
    private DispatchHandler dispatchHandler;
    @Autowired
    private ExchangeContextFactory exchangeContextFactory;
    @Autowired
    private NotifyHandler notifyHandler;

    private final List<ActiveIncident> incidents = new ArrayList<>();

    private final String id1 = "c613ad43-c5ae-4af9-bebd-397f8ebab38e";
    private final String id2 = "bc4c9e33-a2ff-4eab-882c-23ccfe8baa64";
    private final String id3 = "ff9bf15c-43a4-4e03-9aaf-9100e4cf1181";
    private final String id4 = "ec683940-6e68-4de0-8da3-94851257d9ec";
    private final String id5 = "f4e6d360-91d4-4a83-94fb-ad4da938eba0";
    private final String id6 = "f6c01262-68b1-43ef-9353-fadc91436d7d";
    private final String id7 = "0ebffa6b-a54b-49dc-a255-2218f94cd8c5";
    private final String id8 = "647d008d-cf9f-4844-af2e-f4bca1504925";
    private final String id9 = "8f921369-f299-4fb6-b726-5f5f4cdea5db";

    @Before
    public void init() {
        incidents.add(new ActiveIncident(id1, AlertEvent.builder()
                .withTitle("cpu usage > 70%")
                .withDescription("cup usage > 70%")
                .withSeverity("Warning")
                .withDatasourceId(1L)
                .withDatasourceType("grafana")
                .withGroupId(1L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "gateway-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "bj")
                .withLabel("receiver", "alice, bob")
                .build(), "r"));

        incidents.add(new ActiveIncident(id2, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99%")
                .withDescription("dubbo rpc success rate < 99%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(1L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "sz")
                .withLabel("receiver", "alice, bob")
                .build(), "r"));


        incidents.add(new ActiveIncident(id3, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99%")
                .withDescription("dubbo rpc success rate < 99%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "prod")
                .withLabel("region", "sz")
                .withLabel("receiver", "alice, bob")
                .build(), "r"));


        incidents.add(new ActiveIncident(id4, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99%")
                .withDescription("dubbo rpc success rate < 99%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "prod")
                .withLabel("region", "gz")
                .build(), "r"));

        incidents.add(new ActiveIncident(id5, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99%")
                .withDescription("dubbo rpc success rate < 99%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "gz")
                .build(), "r"));

        incidents.add(new ActiveIncident(id6, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 90%")
                .withDescription("dubbo rpc success rate < 90%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "gz")
                .build(), "r"));

        incidents.add(new ActiveIncident(id7, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99.99%")
                .withDescription("dubbo rpc success rate < 99.99%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "gz")
                .build(), "r"));

        incidents.add(new ActiveIncident(id8, AlertEvent.builder()
                .withTitle("dubbo rpc success rate < 99.9%")
                .withDescription("dubbo rpc success rate < 99.9%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "gz")
                .build(), "r"));

        incidents.add(new ActiveIncident(id9, AlertEvent.builder()
                .withTitle("cpu usage = 100%")
                .withDescription("cpu usage = 100%")
                .withSeverity("Critical")
                .withDatasourceId(2L)
                .withDatasourceType("webhook")
                .withGroupId(2L)
                .withStatus("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "auth-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "gz")
                .build(), "r"));


    }

    @Test
    public void testDispatchHandle() throws Exception {
        long defaultGroupId = 2024;
        for (ActiveIncident incident : incidents) {
            try {
                AlertEvent alertEvent = new AlertEvent();
                alertEvent.setAlertId(UUID.randomUUID().toString());
                alertEvent.setTitle("告警标题");
                ExchangeContext exchangeContext = exchangeContextFactory.createExchangeContext(alertEvent, null);
                incident.setGroupId(defaultGroupId);
                exchangeContext.setIncident(incident);
                dispatchHandler.handle(exchangeContext);
                notifyHandler.handle(exchangeContext);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
