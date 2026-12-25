package io.omnitracing.alerthub.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.async.event.AlertEvent;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.MatchCondition;
import io.omnitracing.alerthub.handler.selector.LabelSelector;
import io.omnitracing.alerthub.util.JsonUtils;
import org.junit.After;
import org.junit.Before;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.time.Instant;
import java.util.*;

import static io.omnitracing.alerthub.util.ValueExtractor.extractValues;
import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static org.junit.Assert.*;

@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class LabelSelectorTestSuite {

    private final List<ActiveIncident> incidents = new ArrayList<>();

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private LabelSelector labelSelector;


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


        for (ActiveIncident incident : incidents) {
            cacheManager.storeIncident(incident);
        }
    }

    @After
    public void clear() {
    }

    @Test
    public void testActiveIncidentCache() throws Exception {
        Map<String, ActiveIncident> infos = cacheManager.getIncidentCacheInfos(1L, Sets.newHashSet(id1, id2));
        assertNotNull(infos.get(id1));
        assertEquals("cpu usage > 70%", infos.get(id1).getTitle());

        assertNotNull(infos.get(id2));
        assertEquals("dubbo rpc success rate < 99%", infos.get(id2).getTitle());
    }

    @Test
    public void testLabelSelector() throws Exception {
        Map<String, String> attrs = Maps.newHashMap();
        attrs.put("title", "cpu usage > 70%");

        Map<String, String> labels = Maps.newHashMap();
        labels.put("labels.service_name", "gateway-service");
        labels.put("labels.namespace", "uat");


        long start = System.currentTimeMillis();

        List<ActiveIncident> matches = labelSelector.doSelect(1L, attrs, labels);
        System.out.println(JsonUtils.toString(matches.get(0)));

        assertEquals(1, matches.size());
        assertEquals(matches.get(0).getIncidentId(), id1);



        labels.put("labels.namespace", "prod");
        matches = labelSelector.doSelect(1L, attrs, labels);
        assertEquals(0, matches.size());

        attrs = Maps.newHashMap();
        attrs.put("title", "dubbo rpc success rate < 99%");
        attrs.put("severity", "Critical");
        matches = labelSelector.doSelect(1L, attrs, Collections.emptyMap());

        assertEquals(1, matches.size());

        labels = Maps.newHashMap();
        labels.put("labels.service_name", "auth-service");
        matches = labelSelector.doSelect(2L, attrs, labels);
        assertEquals(3, matches.size());
        assertTrue(matches.stream().map(ActiveIncident::getIncidentId).collect(toList())
                .containsAll(Arrays.asList(id3, id4, id5)));

        labels.put("labels.namespace", "prod");
        matches = labelSelector.doSelect(2L, attrs, labels);
        assertEquals(2, matches.size());
        assertTrue(matches.stream().map(ActiveIncident::getIncidentId).collect(toList())
                .containsAll(Arrays.asList(id3, id4)));

        labels.put("labels.region", "gz");
        matches = labelSelector.doSelect(2L, attrs, labels);
        assertEquals(1, matches.size());
        assertEquals(id4, matches.get(0).getIncidentId());

        System.out.println(System.currentTimeMillis() - start + "/ms");
    }

    @Test
    public void testCompositedLabelSelector() throws Exception {
        AlertEvent event = AlertEvent.builder()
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
//                .withLabel("receiver", "alice, bob")
                .build();

        long start = System.currentTimeMillis();

        List<String[]> conditions = new ArrayList<>();
        conditions.add(new String[] {"title", "severity", "labels.service_name", "labels.namespace", "labels.receiver"});
        conditions.add(new String[] {"title", "severity", "labels.service_name", "labels.namespace", "labels.region"});

        ActiveIncident ref = null;
        for (String[] matchKeys : conditions) {
            Map<String, List<String>> matchKeyGroup = Arrays.stream(matchKeys)
                    .collect(groupingBy(s -> s.startsWith("labels.") ? "labels" : "attrs"));

            Map<String, String> attrEqs = extractValues(event, matchKeyGroup.get("attrs"));
            Map<String, String> labelEqs = extractValues(event, matchKeyGroup.get("labels"));

            if (labelEqs.size() != matchKeyGroup.get("labels").size()) {
                continue;
            }

            // match active incident
            List<ActiveIncident> actives = labelSelector.doSelect(event.getGroupId(), attrEqs, labelEqs);
            assertEquals(1, actives.size());

            if (!actives.isEmpty()) {
                ref = actives.stream().max(
                        (i1, i2) -> (int) (i2.getLastTime() - i1.getLastTime())).get();
                break;
            }
        }
        assertNotNull(ref);
        assertEquals(id3, ref.getIncidentId());

        ObjectMapper objectMapper = new ObjectMapper();
        System.out.println(objectMapper.writeValueAsString(ref));


        System.out.println(System.currentTimeMillis() - start + "/ms");
    }


    @Test
    public void testCompositeMatchConditions() throws Exception {

        List<MatchCondition[]> compositeConditions = new ArrayList<>();
        compositeConditions.add(new MatchCondition[]{
            new MatchCondition("title", "in", new String[]{
                    "dubbo rpc success rate < 99%",
                    "dubbo rpc success rate < 99.9%"
            }), new MatchCondition("labels.service_name", "in", new String[]{
                    "gateway-service", "auth-service"
            }),
        });
        // or
        compositeConditions.add(new MatchCondition[]{
                new MatchCondition("title", "notin", new String[]{
                        "dubbo rpc success rate < 99%",
                        "dubbo rpc success rate < 99.9%",
                        "dubbo rpc success rate < 99.99%"
                }), new MatchCondition("labels.service_name", "in", new String[]{
                    "gateway-service", "auth-service"
                }), new MatchCondition("labels.region", "notin", new String[]{
                    "sz", "bj"
                }),
        });

        long start = System.currentTimeMillis();

        List<ActiveIncident> result = labelSelector.doSelect(2L, compositeConditions);
        for (ActiveIncident item : result) {
            System.out.println(item.getIncidentId() + ": " + item.getTitle());
        }

        assertTrue(result.stream().map(ActiveIncident::getIncidentId).collect(toList())
                .containsAll(Arrays.asList(id3, id4, id5, id8, id9)));

        System.out.println(System.currentTimeMillis() - start + "/ms");
    }

}
