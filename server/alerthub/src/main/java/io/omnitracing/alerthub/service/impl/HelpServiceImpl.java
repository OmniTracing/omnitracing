package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.bo.resp.LabelDictItemRespBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.HelpService;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.web.controller.req.LabelKeysQuery;
import io.omnitracing.alerthub.web.controller.req.LabelValueQuery;
import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.search.SearchRequest;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.client.RequestOptions;
import org.elasticsearch.client.RestHighLevelClient;
import org.elasticsearch.index.query.QueryBuilders;
import org.elasticsearch.search.aggregations.AggregationBuilder;
import org.elasticsearch.search.aggregations.AggregationBuilders;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.filter.ParsedFilter;
import org.elasticsearch.search.aggregations.bucket.nested.ParsedNested;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedStringTerms;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;
import org.elasticsearch.search.aggregations.bucket.terms.TermsAggregationBuilder;
import org.elasticsearch.search.builder.SearchSourceBuilder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

import static io.omnitracing.alerthub.exception.ValidationErrorCode.PARAM_ERROR;

/**
 * @create 2024/1/25 17:11
 * @description
 */
@Service
@Slf4j
public class HelpServiceImpl implements HelpService {

    @Autowired
    private RestHighLevelClient restHighLevelClient;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    private static final String LABEL_PREFIX = "labels.";

    @Override
    public List<SelectionItemVO> labelKeys() {
        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        long startTimeSecond = System.currentTimeMillis() / 1000;
        //默认查询最近七天内记录
        searchSourceBuilder.query(QueryBuilders.rangeQuery("startTime")
                .gte(startTimeSecond - (apolloApplicationConfig.getLabelsKeyEarliestTime()))
                .lte(startTimeSecond));
        searchSourceBuilder.size(0);
        SearchRequest searchRequest = new SearchRequest();

        searchRequest.indices(apolloApplicationConfig.getAlertHubIncidentIndexName());
        AggregationBuilder labelKeyNestedAggr = AggregationBuilders.nested("labels_nested", "labels");
        TermsAggregationBuilder termsAggregationBuilder = AggregationBuilders
                .terms("labels_key_aggs")
                .field("labels.key")
                .size(apolloApplicationConfig.getLabelsKeyMaxCount());
        labelKeyNestedAggr.subAggregation(termsAggregationBuilder);
        searchSourceBuilder.aggregation(labelKeyNestedAggr);
        searchRequest.source(searchSourceBuilder);

        //labels之外的基础属性，在apollo中配置
        List<SelectionItemVO> resultList = JSON.parseArray(apolloApplicationConfig.getAlertHubIncidentBaseLabelKey(), SelectionItemVO.class);
        try {
            String keyDictJson = apolloApplicationConfig.getLabelKeyDictJson();
            List<LabelDictItemRespBO> selectionItemVOS = JSON.parseArray(keyDictJson, LabelDictItemRespBO.class);
            Map<String, LabelDictItemRespBO> labelDictItemBOMap = selectionItemVOS.stream().collect(Collectors.toMap(LabelDictItemRespBO::getLabelName, item -> item));
            SearchResponse response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);

            Aggregations aggregations = response.getAggregations();
            ParsedNested parsedNested = aggregations.get("labels_nested");
            Aggregations nestedAggregations = parsedNested.getAggregations();
            ParsedStringTerms parsedStringTerms = nestedAggregations.get("labels_key_aggs");
            List<? extends Terms.Bucket> buckets = parsedStringTerms.getBuckets();

            for (Terms.Bucket bucket : buckets) {
                //前端交互key和value一致需要
                String labelsConvertContent = LABEL_PREFIX + bucket.getKey().toString();
                LabelDictItemRespBO dictItemBO = labelDictItemBOMap.get(labelsConvertContent);
                String labelName = labelsConvertContent;
                if (dictItemBO != null) {
                    labelName = dictItemBO.getLabelTransformName();
                }
                resultList.add(new SelectionItemVO(labelName, labelsConvertContent));
            }
        } catch (Exception e) {
            log.error("es query error:", e);
        }
        resultList.sort((item1, item2) -> {
            String label1 = String.valueOf(item1.getLabel());
            String label2 = String.valueOf(item2.getLabel());
            return label1.compareTo(label2);
        });
        return resultList;
    }

    @Override
    public List<SelectionItemVO> labelValues(LabelValueQuery query) {
        Map<String, List<SelectionItemVO>> defaultMatchValueMap = apolloApplicationConfig.getLabelValueDefaultMap();
        List<SelectionItemVO> defaultMatchResult = defaultMatchValueMap.get(query.getLabelKey());
        if (!CollectionUtils.isEmpty(defaultMatchResult)) {
            return defaultMatchResult;
        }
        if (!query.getLabelKey().startsWith(LABEL_PREFIX)) {
            return Collections.emptyList();
        }
        String labelKey = query.getLabelKey().replaceAll(LABEL_PREFIX, "");
        AssertUtils.isNotBlank(labelKey, PARAM_ERROR.getMessage());

        SearchSourceBuilder searchSourceBuilder = new SearchSourceBuilder();
        searchSourceBuilder.size(0);
        SearchRequest searchRequest = new SearchRequest();
        searchRequest.indices(apolloApplicationConfig.getAlertHubIncidentIndexName());
        AggregationBuilder labelKeyNestedAggr = AggregationBuilders.nested("labels_nested", "labels");

        AggregationBuilder filterLabelsBuilder = AggregationBuilders.filter("filter_labels_val", QueryBuilders.boolQuery()
                .filter(QueryBuilders.termQuery("labels.key", labelKey)));


        TermsAggregationBuilder termsAggregationBuilder = AggregationBuilders
                .terms("term_label_val")
                .field("labels.val")
                //最多50种label
                .size(50);

        filterLabelsBuilder.subAggregation(termsAggregationBuilder);

        labelKeyNestedAggr.subAggregation(filterLabelsBuilder);
        searchSourceBuilder.aggregation(labelKeyNestedAggr);
        searchRequest.source(searchSourceBuilder);
        SearchResponse response = null;
        try {
            response = restHighLevelClient.search(searchRequest, RequestOptions.DEFAULT);
        } catch (IOException e) {
            log.error("es query error:", e);
        }
        Aggregations aggregations = response.getAggregations();
        ParsedNested parsedNested = aggregations.get("labels_nested");
        Aggregations nestedAggregations = parsedNested.getAggregations();
        ParsedFilter parsedFilter = nestedAggregations.get("filter_labels_val");
        ParsedStringTerms parsedStringTerms = parsedFilter.getAggregations().get("term_label_val");
        List<? extends Terms.Bucket> buckets = parsedStringTerms.getBuckets();
        List<SelectionItemVO> selectionItemVOS = new ArrayList<>();
        for (Terms.Bucket bucket : buckets) {
            SelectionItemVO selectionItemVO = new SelectionItemVO();
            selectionItemVO.setLabel(bucket.getKeyAsString());
            selectionItemVO.setValue(bucket.getKeyAsString());
            selectionItemVOS.add(selectionItemVO);
        }
        return selectionItemVOS;
    }

}
