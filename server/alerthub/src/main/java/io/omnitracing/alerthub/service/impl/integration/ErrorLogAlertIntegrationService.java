//package io.omnitracing.alerthub.service.impl.integration;
//
//import io.omnitracing.alerthub.DatasourceEnum;
//import io.omnitracing.alerthub.async.event.AlertEvent;
//import io.omnitracing.alerthub.common.constants.AlertEventConstants;
//import io.omnitracing.alerthub.config.ApolloApplicationConfig;
//import io.omnitracing.alerthub.service.AlertIntegrationService;
//import io.omnitracing.alerthub.util.AlertIntegrationFactoryUtils;
//import io.omnitracing.alerthub.web.controller.resp.integration.ErrorLogRsp;
//import io.omnitracing.alerthub.util.JsonUtils;
//import lombok.extern.slf4j.Slf4j;
//import org.apache.commons.lang3.StringUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.stereotype.Service;
//
//import java.util.HashMap;
//import java.util.Map;
//import java.util.regex.Matcher;
//import java.util.regex.Pattern;
//
///**
// * @create 2024/1/4 20:17
// */
//@Slf4j
//@Service("errorLogAlertIntegrationService")
//public class ErrorLogAlertIntegrationService extends AlertIntegrationService {
//
//    private static final String TRACE_ID_ATTR_KEY = "trace_id";
//    private static final String WC_ATTR_KEY = "window_counter";
//
//    /**
//     * ES索引名字
//     */
//    private final static String INDEX_NAME = "index_name";
//
//    @Autowired
//    private ApolloApplicationConfig apolloApplicationConfig;
//
//    @Override
//    public AlertEvent integration(String key, String body) {
//        if (StringUtils.isBlank(body)) {
//            return null;
//        }
//        ErrorLogRsp errorLogRsp = JsonUtils.toObject(body, ErrorLogRsp.class);
//        log.info("ErrorLogAlertIntegrationService alertEvent={}", errorLogRsp);
//        HashMap<String, String> labels = new HashMap<>();
//        // 匹配groupId
//        long groupId = apolloApplicationConfig.getDefaultGroupId();
//        Map<String, String> logRspLabels = errorLogRsp.getLabels();
//        if (logRspLabels != null) {
//            // 放入label
//            labels.putAll(logRspLabels);
//        }
//        if (errorLogRsp.getAttributes() != null) {
////            labels.putAll(errorLogRsp.getAttributes());
//            if (errorLogRsp.getAttributes().containsKey(TRACE_ID_ATTR_KEY)) {
//                labels.putIfAbsent(TRACE_ID_ATTR_KEY, errorLogRsp.getAttributes().get(TRACE_ID_ATTR_KEY));
//            }
//            if (errorLogRsp.getAttributes().containsKey(WC_ATTR_KEY)) {
//                labels.putIfAbsent(WC_ATTR_KEY, errorLogRsp.getAttributes().get(WC_ATTR_KEY));
//            }
//        }
//        if (StringUtils.isBlank(labels.get(AlertEvent.TRACE_ID_LABEL)) && StringUtils.isNotBlank(errorLogRsp.getDescription())) {
//            String regex = "\\[([a-zA-Z0-9]{32})\\]";
//            Pattern pattern = Pattern.compile(regex);
//            Matcher matcher = pattern.matcher(errorLogRsp.getDescription());
//            while (matcher.find()) {
//                String value = matcher.group(1);
//                labels.put(AlertEvent.TRACE_ID_LABEL, value);
//                break;
//            }
//        }
//        labels.put("datasource_id", errorLogRsp.getDatasourceId() + "");
//        labels.put("cate", "error_log");
//        return AlertEvent.builder()
//                .withStartTime(errorLogRsp.getStartTime())
//                .withTitle(errorLogRsp.getTitle())
//                .withDescription(errorLogRsp.getDescription())
//                .withStatus(errorLogRsp.getStatus()) // 1为告警，0为恢复
//                .withLabels(labels)
//                .withDatasourceType(DatasourceEnum.ERROR_LOG.getCode())
//                .withDatasourceName(DatasourceEnum.ERROR_LOG.getName())
//                .withDatasourceId(errorLogRsp.getDatasourceId())
//                .withEventCnt(errorLogRsp.getFlinkStreamCount())
//                .withLastTime(errorLogRsp.getStartTime())
//                .withSeverity(errorLogRsp.getSeverity())
//                .withGroupId(groupId)
//                .build();
//    }
//
//    @Override
//    public void afterPropertiesSet() throws Exception {
//        AlertIntegrationFactoryUtils.set(DatasourceEnum.ERROR_LOG.getCode(), this);
//    }
//}
