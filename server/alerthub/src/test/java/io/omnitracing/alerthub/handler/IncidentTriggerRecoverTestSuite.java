package io.omnitracing.alerthub.handler;

import com.google.common.collect.Maps;
import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.async.EventBus;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.async.event.AlertMergeToIncidentEvent;
import io.omnitracing.alerthub.async.event.AlertRecoverEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.service.IncidentService;
import io.omnitracing.alerthub.util.UidGenerator;
import io.omnitracing.alerthub.util.ValueExtractor;
import org.junit.After;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.time.Instant;
import java.util.*;

import static java.util.Arrays.asList;
import static org.junit.Assert.*;

@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class IncidentTriggerRecoverTestSuite {

    private final List<ActiveIncident> incidents = new ArrayList<>();

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private IncidentService incidentService;

    @Autowired
    private EventBus eventBus;

    private String id1 = UUID.randomUUID().toString().replace("-", "");

    @Before
    public void init() {
    }

    @After
    public void clear() {}

    @Test
    public void testTriggerAlert() throws Exception {
        AlertEvent event =  AlertEvent.builder()
                .withTitle("cpu usage > 70%")
                .withDescription("cup usage > 70%")
                .withSeverity("warning")
                .withStatus("warning")
                .withDatasourceId(1L)
                .withDatasourceType("grafana")
                .withGroupId(1L)
                .withGroupName("公共支持组")
                .withProgress("triggered")
                .withStartTime(Instant.now().getEpochSecond())
                .withLabel("service_name", "gateway-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "bj")
                .withLabel("receiver", "alice, bob")
                .build();
        eventBus.publishEvent(AlertMergeToIncidentEvent.toIncidentEvent(event, new ActiveIncident(id1, event, "r")));

        boolean exists = incidentService.existsIncident(1L, id1);
        assertTrue(exists);
    }

    @Test
    public void testIncidentRecover() {
        final String iid = UidGenerator.genUUID();
        final long gid = 1;
        long lastTime;

        long nowSeconds = Instant.now().getEpochSecond();
        AlertEvent event1 =  AlertEvent.builder()
                .withTitle("Event 1")
                .withDescription("cup usage > 70%")
                .withSeverity("critical")
                .withStatus("critical")
                .withDatasourceId(1L)
                .withDatasourceType("grafana")
                .withGroupId(gid)
                .withGroupName("公共支持组")
                .withProgress("triggered")
                .withStartTime(nowSeconds)
                .withLastTime(nowSeconds)
                .withLabel("service_name", "gateway-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "bj")
                .withLabel("receiver", "alice, bob")
                .build();
        eventBus.publishEvent(event1);
        eventBus.publishEvent(AlertMergeToIncidentEvent.toIncidentEvent(event1, new ActiveIncident(iid, event1, "r")));
        lastTime = event1.getLastTime();

        ActiveIncident incident = cacheManager.getIncidentCacheInfo(gid, iid);
        assertNotNull(incident);
        assertEquals(1, incident.getAlertCnt());
        assertEquals(lastTime, incident.getLastTime());
        assertEquals(event1.getHash(), incident.getHash());

        nowSeconds = Instant.now().getEpochSecond();
        AlertEvent event2 =  AlertEvent.builder()
                .withTitle("Event 2")
                .withDescription("cup usage > 90%")
                .withSeverity("critical")
                .withStatus("critical")
                .withDatasourceId(1L)
                .withDatasourceType("grafana")
                .withGroupId(gid)
                .withGroupName("公共支持组")
                .withProgress("triggered")
                .withStartTime(nowSeconds)
                .withLastTime(nowSeconds)
                .withLabel("service_name", "gateway-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "bj")
                .withLabel("receiver", "alice, bob")
                .build();
        eventBus.publishEvent(event2);
        eventBus.publishEvent(AlertMergeToIncidentEvent.toIncidentEvent(event2, incident));
        lastTime = event2.getLastTime();

        incident = cacheManager.getIncidentCacheInfo(gid, iid);
        assertNotNull(incident);
        assertEquals(2, incident.getAlertCnt());
        assertEquals(lastTime, incident.getLastTime());
        assertNotEquals(event2.getHash(), incident.getHash());

        nowSeconds = Instant.now().getEpochSecond();
        AlertEvent event1_repeat =  AlertEvent.builder()
                .withTitle("Event 1")
                .withDescription("cup usage > 70%")
                .withSeverity("critical")
                .withStatus("critical")
                .withDatasourceId(1L)
                .withDatasourceType("grafana")
                .withGroupId(gid)
                .withGroupName("公共支持组")
                .withProgress("triggered")
                .withStartTime(nowSeconds)
                .withLastTime(nowSeconds)
                .withLabel("service_name", "gateway-service")
                .withLabel("namespace", "uat")
                .withLabel("region", "bj")
                .withLabel("receiver", "alice, bob")
                .build();
        eventBus.publishEvent(event1_repeat);
        eventBus.publishEvent(AlertMergeToIncidentEvent.toIncidentEvent(event1_repeat, incident));
        lastTime = event1_repeat.getLastTime();
        incident = cacheManager.getIncidentCacheInfo(gid, iid);
        assertNotNull(incident);
        assertEquals(3, incident.getAlertCnt());
        assertEquals(lastTime, incident.getLastTime());

        int relativeHashCnt = cacheManager.countTriggeringAlerts(iid);
        assertEquals(2, relativeHashCnt);

        eventBus.publishEvent(AlertRecoverEvent.toRecoverEvent(event2));
        relativeHashCnt = cacheManager.countTriggeringAlerts(iid);
        assertEquals(1, relativeHashCnt);

        eventBus.publishEvent(AlertRecoverEvent.toRecoverEvent(event1_repeat));
        relativeHashCnt = cacheManager.countTriggeringAlerts(iid);
        assertEquals(0, relativeHashCnt);

        // equals condition
        Map<String, String> targetMap = ValueExtractor.extractValues(
                incident, asList("title", "labels.service_name", "labels.region"));
        boolean equals = Maps.difference(targetMap, targetMap).areEqual();
        assertTrue(equals);

        // 缓存清理
        incident = cacheManager.getIncidentCacheInfo(gid, iid);
        assertNull(incident);

        HisIncidentPO po = incidentService.findIncidentById(iid);
        assertEquals(0, po.getStatus());
        assertTrue(po.getRecoverTime() > 0);
        assertTrue(po.getCloseTime() > 0);
        assertEquals("closed", po.getProgress());

    }


}
