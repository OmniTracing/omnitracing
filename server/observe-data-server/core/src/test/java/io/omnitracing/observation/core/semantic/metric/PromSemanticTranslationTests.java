package io.omnitracing.observation.core.semantic.metric;

import com.google.common.collect.Lists;
import io.omnitracing.observation.core.common.enums.metric.LabelOperate;
import io.omnitracing.observation.core.common.enums.metric.MetricType;
import io.omnitracing.observation.core.model.metric.DataPoint;
import io.omnitracing.observation.core.model.metric.LabelFilter;
import io.omnitracing.observation.core.model.metric.MetricGroup;
import io.omnitracing.observation.core.model.metric.MetricRegistry;
import io.omnitracing.observation.core.remote.PrometheusFeignService;
import io.omnitracing.observation.core.semantic.metric.parser.ComplexMetricPromqlParser;
import io.omnitracing.observation.core.semantic.metric.parser.MetricPromQlParser;
import io.omnitracing.observation.core.semantic.metric.parser.SimpleMetricPromQlParser;
import io.omnitracing.observation.core.storage.metric.MetricStorage;
import io.omnitracing.observation.core.utils.JsonUtils;
import org.junit.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

/**
 * Unit tests for Prometheus semantic PromQL translation.
 */
public class PromSemanticTranslationTests {

    @Test
    public void TestMetricPromQlTranslation(){
        String mg1 = "{\"metric_group_id\":3,\"metric_group_key\":\"demo-custom-metric-2\",\"metric_group_alias\":\"自定义指标组2\",\"metric_group_key_desc\":\"自定义指标组2(demo-custom-metric-2)\",\"source\":\"CUSTOM\",\"target_id\":\"demo-job\",\"metrics\":[{\"id\":4,\"metric_group_id\":3,\"metric_key\":\"http_custom_01\",\"metric_type\":\"SIMPLE\",\"metric_alias\":\"http自定义指标01\",\"group_type\":\"SUM\",\"description\":\"\",\"unit\":\"ms\",\"data_type\":\"GAUGE\",\"compute_type\":\"RATE\",\"source\":\"CUSTOM\",\"display\":1},{\"id\":5,\"metric_group_id\":3,\"metric_key\":\"http_custom_02\",\"metric_type\":\"SIMPLE\",\"metric_alias\":\"http自定义指标02\",\"group_type\":\"SUM\",\"description\":\"\",\"unit\":\"ms\",\"data_type\":\"COUNTER\",\"compute_type\":\"RATE\",\"source\":\"CUSTOM\",\"display\":1},{\"id\":6,\"metric_group_id\":3,\"metric_key\":\"http_custom_03\",\"metric_type\":\"COMPLEX\",\"metric_alias\":\"http自定义指标03\",\"sub_query_metrics\":\"[{\\\"metric_alias\\\":\\\"http自定义指标01\\\",\\\"metric_id\\\":4,\\\"label_filters\\\":[{\\\"label_key\\\":\\\"custom_label_01\\\",\\\"op\\\":\\\"!~\\\",\\\"values\\\":[\\\"00\\\"]},{\\\"label_key\\\":\\\"custom_label_02\\\",\\\"op\\\":\\\"=~\\\",\\\"values\\\":[\\\"123213\\\"]}]},{\\\"metric_alias\\\":\\\"http自定义指标02\\\",\\\"metric_id\\\":\\\"5\\\",\\\"label_filters\\\":[{\\\"label_key\\\":\\\"custom_label_02\\\",\\\"op\\\":\\\"==\\\",\\\"values\\\":[]}]}]\",\"composite_metric_expression\":\"($0 + $m5) / $1\",\"description\":\"\",\"unit\":\"%\",\"source\":\"CUSTOM\",\"display\":1},{\"id\":7,\"metric_group_id\":3,\"metric_key\":\"http_custom_02\",\"metric_type\":\"SIMPLE\",\"metric_alias\":\"http自定义指标03\",\"description\":\"\",\"unit\":\"ms\",\"data_type\":\"HISTOGRAM\",\"compute_type\":\"QUANTILE\",\"quantile_value\":99,\"source\":\"CUSTOM\",\"display\":1}],\"labels\":[{\"id\":4,\"metric_group_id\":3,\"label_key\":\"custom_label_01\",\"source\":\"CUSTOM\",\"label_alias\":\"自定义纬度01\"},{\"id\":5,\"metric_group_id\":3,\"label_key\":\"custom_label_02\",\"source\":\"CUSTOM\",\"label_alias\":\"自定义纬度02\"}],\"metric_registry_desc\":\"http自定义指标01,http自定义指标02\",\"metric_label_desc\":\"自定义纬度01,自定义纬度02\"}";
        List<LabelFilter> labelsFilters = new ArrayList<>();
        labelsFilters.add(new LabelFilter("custom_label_01", LabelOperate.EQ, Arrays.asList("1144")));
        labelsFilters.add(new LabelFilter("custom_label_02", LabelOperate.RE, Arrays.asList("11","22*")));
        labelsFilters.add(new LabelFilter("custom_label_03", LabelOperate.NEQ, Arrays.asList("xx")));
        List<String> groupBy = new ArrayList<>();
        groupBy.add("custom_label_01");


        MetricGroup metricGroup1 = JsonUtils.toObject(mg1, MetricGroup.class);
        for (MetricRegistry metricRegistry : metricGroup1.getMetricRegistries()) {
            metricRegistry.setLabelKey(new HashSet<>(Arrays.asList("custom_label_01","custom_label_02")));
        }
        for (MetricRegistry metricRegistry : metricGroup1.getMetricRegistries()) {
            MetricPromQlParser parser;
            switch (metricRegistry.getMetricType()) {
                case SIMPLE:
                    parser = new SimpleMetricPromQlParser(metricGroup1, labelsFilters, "60s", metricRegistry.getId(), groupBy, "uat");
                    break;
                case COMPLEX:
                    parser = new ComplexMetricPromqlParser(metricGroup1, labelsFilters, "60s", metricRegistry.getId(), groupBy, "uat");
                    break;
                default:
                    continue;
            }
            String ql = parser.parser();
            assertNotNull(ql);
            assertFalse(ql.isEmpty());
        }
    }

    @Test
    public void TestExtractVariables(){
//        System.out.println(extractVariables("$0+$142+$m0"));
//        System.out.println(extractVariables("$asdf+$撒打算+$m1012"));
//        System.out.println(extractVariables("$-1+$1+$啊"));
//        System.out.println(extractVariables("$0+$1+$010"));
//        System.out.println(extractVariables("$0+$1+$m010/$m啊13+$1m"));

        System.out.println(isNumeric("0"));
        System.out.println(isMidNumeric("m1"));

    }

    private Set<String> extractVariables(String expression) {
        String pattern = "\\$(?:0|[1-9]\\d*|m[1-9]\\d*)";

        Pattern p = Pattern.compile(pattern);
        Matcher m = p.matcher(expression);

        Set<String> variables = new LinkedHashSet<>();
        while (m.find()) {
            variables.add(m.group());
        }

        return variables;
    }


    public static boolean isNumeric(String str) {
        if (str == null || str.isEmpty()) return false;
        return str.matches("\\d+");
    }
    public static boolean isMidNumeric(String str) {
        if (str == null || str.isEmpty()) return false;
        return str.matches("m\\d+");
    }
}
