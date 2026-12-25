package io.omnitracing.alerthub.util;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.elasticsearch.action.search.SearchResponse;
import org.elasticsearch.search.SearchHit;
import org.elasticsearch.search.aggregations.Aggregations;
import org.elasticsearch.search.aggregations.bucket.terms.ParsedStringTerms;
import org.elasticsearch.search.aggregations.bucket.terms.Terms;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @create 2024/1/15 16:28
 * @description
 */
@Slf4j
public class EsResponseUtil {

    private static final String ID = "id";

    public static <T> T resultOne(SearchResponse response, Class<T> clazz) {
        SearchHit[] result = response.getHits().getHits();
        T value = null;
        if (result.length > 0) {
            SearchHit documentFields = result[0];
            String itemJson = documentFields.getSourceAsString();
            value = JSON.parseObject(itemJson, clazz);
        }
        return value;
    }

    public static Map<String, Long> resultBuckets(SearchResponse response, String aggregationName) {
        Aggregations aggregations = response.getAggregations();
        ParsedStringTerms parsedStringTerms = aggregations.get(aggregationName);
        List<? extends Terms.Bucket> buckets = parsedStringTerms.getBuckets();
        Map<String, Long> resultMap = new HashMap<>();
        for (Terms.Bucket bucket : buckets) {
            resultMap.put(bucket.getKey().toString(), bucket.getDocCount());
        }
        return resultMap;
    }

    public static <T> List<T> resultList(SearchResponse response, Class<T> clazz) {
        SearchHit[] result = response.getHits().getHits();
        List<T> resultList = new ArrayList<>(result.length);
        if (result.length > 0) {
            for (SearchHit documentFields : result) {
                String itemJson = documentFields.getSourceAsString();
                T value = JSON.parseObject(itemJson, clazz);
                setId(clazz, value, documentFields);
                resultList.add(value);
            }
        }
        return resultList;
    }

    private static void setId(Class clazz, Object value, SearchHit documentFields) {
        Field[] fields = clazz.getDeclaredFields();
        for (Field field : fields) {
            field.setAccessible(true);
            if (ID.equals(field.getName())) {
                try {
                    if (field.getType().equals(String.class)) {
                        field.set(value, documentFields.getId());
                    } else if (field.getType().equals(Integer.class)) {
                        field.set(value, Integer.valueOf(documentFields.getId()));
                    } else if (field.getType().equals(Long.class)) {
                        field.set(value, Long.valueOf(documentFields.getId()));
                    }
                } catch (IllegalAccessException e) {
                    throw new RuntimeException(e);
                }
            }
        }
    }

}
