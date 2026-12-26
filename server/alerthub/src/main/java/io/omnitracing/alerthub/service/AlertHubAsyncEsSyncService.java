package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.repository.domain.AlertEventPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentPO;
import io.omnitracing.alerthub.repository.domain.HisIncidentRespondersPO;
import io.omnitracing.alerthub.repository.mapper.AlertEventMapper;
import io.omnitracing.alerthub.repository.mapper.HisIncidentMapper;
import io.omnitracing.alerthub.repository.mapper.HisIncidentRespondersMapper;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.elasticsearch.ElasticsearchStatusException;
import org.elasticsearch.action.index.IndexRequest;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.client.indices.CreateIndexRequest;
import org.elasticsearch.client.indices.GetIndexRequest;
import org.elasticsearch.xcontent.XContentType;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Lightweight async Elasticsearch sync replacing Flink MySQL-CDC jobs in Lite mode.
 * Controlled via {@code alerthub.es.sync.mode=async|cdc}.
 */
@Slf4j
@Service
public class AlertHubAsyncEsSyncService {

    private static final String MODE_ASYNC = "async";
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern(DateUtil.DEFAULT_DATE_TIME_PATTERN);

    @org.springframework.beans.factory.annotation.Autowired
    private RestHighLevelClient restHighLevelClient;
    @org.springframework.beans.factory.annotation.Autowired
    private ApolloApplicationConfig config;
    @org.springframework.beans.factory.annotation.Autowired
    private HisIncidentMapper incidentMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private HisIncidentRespondersMapper incidentRespondersMapper;
    @org.springframework.beans.factory.annotation.Autowired
    private AlertEventMapper alertEventMapper;
    @org.springframework.beans.factory.annotation.Autowired
    @Qualifier("asyncTaskExecutor")
    private Executor asyncTaskExecutor;

    private final AtomicBoolean incidentIndexReady = new AtomicBoolean(false);
    private final AtomicBoolean eventIndexReady = new AtomicBoolean(false);

    public AlertHubAsyncEsSyncService() {
    }

    public boolean isAsyncEnabled() {
        return MODE_ASYNC.equalsIgnoreCase(config.getEsSyncMode());
    }

    public void syncAlertEventAsync(AlertEventPO po) {
        if (!isAsyncEnabled() || po == null || po.getId() == null) {
            return;
        }
        Map<String, Object> doc = buildEventDocument(po);
        String docId = String.valueOf(po.getId());
        runAfterCommitAsync(() -> indexDocument(
                config.getAlertHubEventIndexName(), eventIndexReady, docId, doc, AlertHubAsyncEsSyncService::eventMapping));
    }

    public void syncAlertEventByIdAsync(Long id) {
        if (!isAsyncEnabled() || id == null) {
            return;
        }
        runAfterCommitAsync(() -> {
            AlertEventPO po = alertEventMapper.selectById(id);
            if (po == null || po.getId() == null) {
                return;
            }
            indexDocument(
                    config.getAlertHubEventIndexName(),
                    eventIndexReady,
                    String.valueOf(po.getId()),
                    buildEventDocument(po),
                    AlertHubAsyncEsSyncService::eventMapping
            );
        });
    }

    public void syncIncidentByIncidentIdAsync(String incidentId) {
        if (!isAsyncEnabled() || StringUtils.isBlank(incidentId)) {
            return;
        }
        runAfterCommitAsync(() -> {
            HisIncidentPO po = incidentMapper.selectOne(new LambdaQueryWrapper<HisIncidentPO>()
                    .eq(HisIncidentPO::getIncidentId, incidentId));
            indexIncident(po);
        });
    }

    public void syncIncidentByIdAsync(Long id) {
        if (!isAsyncEnabled() || id == null) {
            return;
        }
        runAfterCommitAsync(() -> indexIncident(incidentMapper.selectById(id)));
    }

    public void syncIncidentsByIncidentIdsAsync(Collection<String> incidentIds) {
        if (!isAsyncEnabled() || incidentIds == null || incidentIds.isEmpty()) {
            return;
        }
        Set<String> uniqueIds = new LinkedHashSet<>();
        for (String id : incidentIds) {
            if (StringUtils.isNotBlank(id)) {
                uniqueIds.add(id);
            }
        }
        for (String id : uniqueIds) {
            syncIncidentByIncidentIdAsync(id);
        }
    }

    public static Map<String, Object> buildEventDocument(AlertEventPO po) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("id", po.getId());
        doc.put("groupId", po.getGroupId());
        doc.put("datasourceId", po.getDatasourceId());
        doc.put("title", po.getTitle());
        doc.put("description", po.getDescription());
        doc.put("alertId", po.getAlertId());
        doc.put("hash", po.getHash());
        doc.put("status", po.getStatus());
        doc.put("severity", po.getSeverity());
        doc.put("eventTime", po.getEventTime());
        doc.put("labels", parseLabels(po.getLabels()));
        doc.put("createBy", po.getCreateBy());
        doc.put("createAt", formatDateTime(po.getCreateAt()));
        doc.put("updateBy", po.getUpdateBy());
        doc.put("updateAt", formatDateTime(po.getUpdateAt()));
        doc.put("deleted", StringUtils.defaultIfBlank(po.getDeleted(), "n"));
        doc.put("datasourceType", po.getDatasourceType());
        doc.put("startTime", po.getEventTime());
        return doc;
    }

    public static Map<String, Object> buildIncidentDocument(
            HisIncidentPO po,
            List<HisIncidentRespondersPO> responders
    ) {
        Map<String, Object> doc = new LinkedHashMap<>();
        doc.put("id", po.getId());
        doc.put("incidentId", po.getIncidentId());
        doc.put("hash", po.getHash());
        doc.put("title", po.getTitle());
        doc.put("description", po.getDescription());
        doc.put("rootCause", po.getRootCause());
        doc.put("impact", po.getImpact());
        doc.put("resolution", po.getResolution());
        doc.put("severity", po.getSeverity());
        doc.put("status", po.getStatus());
        doc.put("alertCnt", po.getAlertCnt());
        doc.put("groupId", po.getGroupId());
        doc.put("groupName", po.getGroupName());
        doc.put("datasourceId", po.getDatasourceId());
        doc.put("datasourceName", "");
        doc.put("progress", po.getProgress());
        doc.put("aggMode", po.getAggrMode());
        doc.put("startTime", po.getStartTime());
        doc.put("lastTime", po.getLastTime());
        doc.put("recoverTime", po.getRecoverTime());
        doc.put("closeTime", po.getCloseTime());
        doc.put("snoozedBefore", po.getSnoozedBefore());
        doc.put("creatorId", po.getCreatorId());
        doc.put("closerId", po.getCloserId());
        doc.put("labels", parseLabels(po.getLabels()));
        doc.put("responders", convertResponders(responders));
        doc.put("deleted", StringUtils.defaultIfBlank(po.getDeleted(), "n"));
        return doc;
    }

    private void indexIncident(HisIncidentPO po) {
        if (po == null || po.getId() == null) {
            return;
        }
        List<HisIncidentRespondersPO> responders = StringUtils.isBlank(po.getIncidentId())
                ? Collections.emptyList()
                : incidentRespondersMapper.selectList(new LambdaQueryWrapper<HisIncidentRespondersPO>()
                        .eq(HisIncidentRespondersPO::getIncidentId, po.getIncidentId()));
        Map<String, Object> doc = buildIncidentDocument(po, responders);
        indexDocument(
                config.getAlertHubIncidentIndexName(),
                incidentIndexReady,
                String.valueOf(po.getId()),
                doc,
                AlertHubAsyncEsSyncService::incidentMapping
        );
    }

    private void indexDocument(
            String indexName,
            AtomicBoolean readyFlag,
            String docId,
            Map<String, Object> source,
            java.util.function.Supplier<Map<String, Object>> mappingSupplier
    ) {
        if (StringUtils.isBlank(indexName)) {
            log.warn("ES index name is blank; skipping async sync for docId={}", docId);
            return;
        }
        try {
            ensureIndexExists(indexName, readyFlag, mappingSupplier.get());
            String json = OBJECT_MAPPER.writeValueAsString(source);
            IndexRequest request = new IndexRequest(indexName)
                    .id(docId)
                    .source(json, XContentType.JSON);
            restHighLevelClient.index(request, RequestOptions.DEFAULT);
        } catch (Exception e) {
            log.error("Async ES sync failed: index={}, id={}, error={}", indexName, docId, e.getMessage(), e);
        }
    }

    private void ensureIndexExists(String indexName, AtomicBoolean readyFlag, Map<String, Object> mapping) throws IOException {
        if (readyFlag.get()) {
            return;
        }
        synchronized (readyFlag) {
            if (readyFlag.get()) {
                return;
            }
            boolean exists = restHighLevelClient.indices().exists(new GetIndexRequest(indexName), RequestOptions.DEFAULT);
            if (!exists) {
                CreateIndexRequest create = new CreateIndexRequest(indexName);
                create.settings(Map.of("number_of_shards", 1, "number_of_replicas", 0));
                create.mapping(mapping);
                try {
                    restHighLevelClient.indices().create(create, RequestOptions.DEFAULT);
                    log.info("Created ES index with nested mappings: {}", indexName);
                } catch (ElasticsearchStatusException e) {
                    if (e.getMessage() == null || !e.getMessage().contains("resource_already_exists_exception")) {
                        throw e;
                    }
                }
            }
            readyFlag.set(true);
        }
    }

    private void runAfterCommitAsync(Runnable task) {
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    dispatch(task);
                }
            });
            return;
        }
        dispatch(task);
    }

    private void dispatch(Runnable task) {
        try {
            asyncTaskExecutor.execute(() -> {
                try {
                    task.run();
                } catch (Exception e) {
                    log.error("Unexpected error in async ES sync task", e);
                }
            });
        } catch (Exception e) {
            log.error("Failed to enqueue async ES sync task", e);
        }
    }

    private static List<Map<String, String>> parseLabels(String labelsJson) {
        if (StringUtils.isBlank(labelsJson)) {
            return Collections.emptyList();
        }
        try {
            JsonNode root = OBJECT_MAPPER.readTree(labelsJson);
            if (root == null || !root.isObject()) {
                return Collections.emptyList();
            }
            List<Map<String, String>> list = new ArrayList<>();
            root.fields().forEachRemaining(entry -> {
                Map<String, String> item = new LinkedHashMap<>();
                item.put("key", entry.getKey());
                item.put("val", entry.getValue().asText());
                item.put("labelType", "string");
                list.add(item);
            });
            return list;
        } catch (Exception e) {
            log.warn("Failed to parse labels JSON for ES sync: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private static List<Map<String, Object>> convertResponders(List<HisIncidentRespondersPO> responders) {
        if (responders == null || responders.isEmpty()) {
            return Collections.emptyList();
        }
        List<Map<String, Object>> list = new ArrayList<>(responders.size());
        for (HisIncidentRespondersPO r : responders) {
            if (r == null) {
                continue;
            }
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("personId", r.getResponderId());
            item.put("assignedAt", r.getAssignedAt());
            item.put("ackAt", r.getAckAt());
            list.add(item);
        }
        return list;
    }

    private static String formatDateTime(Date date) {
        if (date == null) {
            return null;
        }
        return DATETIME_FMT.format(date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime());
    }

    private static Map<String, Object> nestedLabelsMapping() {
        return Map.of("type", "nested", "properties", Map.of(
                "key", Map.of("type", "keyword"),
                "val", Map.of("type", "keyword"),
                "labelType", Map.of("type", "keyword")
        ));
    }

    private static Map<String, Object> incidentMapping() {
        Map<String, Object> props = new HashMap<>();
        props.put("id", Map.of("type", "long"));
        props.put("incidentId", Map.of("type", "keyword"));
        props.put("hash", Map.of("type", "keyword"));
        props.put("title", Map.of("type", "text", "fields", Map.of("keyword", Map.of("type", "keyword"))));
        props.put("description", Map.of("type", "text"));
        props.put("rootCause", Map.of("type", "text"));
        props.put("impact", Map.of("type", "text"));
        props.put("resolution", Map.of("type", "text"));
        props.put("severity", Map.of("type", "integer"));
        props.put("status", Map.of("type", "integer"));
        props.put("alertCnt", Map.of("type", "long"));
        props.put("groupId", Map.of("type", "long"));
        props.put("groupName", Map.of("type", "keyword"));
        props.put("datasourceId", Map.of("type", "long"));
        props.put("datasourceName", Map.of("type", "keyword"));
        props.put("progress", Map.of("type", "keyword"));
        props.put("aggMode", Map.of("type", "keyword"));
        props.put("startTime", Map.of("type", "long"));
        props.put("lastTime", Map.of("type", "long"));
        props.put("recoverTime", Map.of("type", "long"));
        props.put("closeTime", Map.of("type", "long"));
        props.put("snoozedBefore", Map.of("type", "long"));
        props.put("creatorId", Map.of("type", "keyword"));
        props.put("closerId", Map.of("type", "keyword"));
        props.put("deleted", Map.of("type", "keyword"));
        props.put("labels", nestedLabelsMapping());
        props.put("responders", Map.of("type", "nested", "properties", Map.of(
                "personId", Map.of("type", "keyword"),
                "assignedAt", Map.of("type", "long"),
                "ackAt", Map.of("type", "long")
        )));
        return Map.of("properties", props);
    }

    private static Map<String, Object> eventMapping() {
        Map<String, Object> dateType = Map.of(
                "type", "date",
                "format", "yyyy-MM-dd HH:mm:ss||strict_date_optional_time||yyyy-MM-dd||epoch_millis"
        );
        Map<String, Object> props = new HashMap<>();
        props.put("id", Map.of("type", "long"));
        props.put("groupId", Map.of("type", "long"));
        props.put("datasourceId", Map.of("type", "long"));
        props.put("title", Map.of("type", "text"));
        props.put("description", Map.of("type", "text"));
        props.put("alertId", Map.of("type", "keyword"));
        props.put("hash", Map.of("type", "keyword"));
        props.put("status", Map.of("type", "integer"));
        props.put("severity", Map.of("type", "integer"));
        props.put("eventTime", Map.of("type", "long"));
        props.put("startTime", Map.of("type", "long"));
        props.put("createBy", Map.of("type", "keyword"));
        props.put("createAt", dateType);
        props.put("updateBy", Map.of("type", "keyword"));
        props.put("updateAt", dateType);
        props.put("deleted", Map.of("type", "keyword"));
        props.put("datasourceType", Map.of("type", "keyword"));
        props.put("labels", nestedLabelsMapping());
        return Map.of("properties", props);
    }
}
