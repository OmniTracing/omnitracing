package io.omnitracing.alerthub.service.impl;

import com.alibaba.fastjson.JSON;
import io.omnitracing.alerthub.common.bo.req.PrometheusReqBO;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.service.PrometheusService;
import io.omnitracing.alerthub.util.http.HttpFluentUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * @create 2024/4/9 16:08
 * @description 查询普罗米修斯指标
 */
@Service
@Slf4j
public class PrometheusServiceImpl implements PrometheusService {

    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;

    @Override
    public String query(PrometheusReqBO prometheusReqBO) {
        String url = apolloApplicationConfig.getApmIndexUrl();
        if (url == null || url.trim().isEmpty() || prometheusReqBO == null || prometheusReqBO.getQuery() == null || prometheusReqBO.getQuery().trim().isEmpty()) {
            log.warn("apm index query skipped: url or query is blank (url={})", url);
            return null;
        }
        try {
            Map<String,String> params = new HashMap<>(3);
            params.put("query", prometheusReqBO.getQuery());
            if(prometheusReqBO.getStart()!=null) {
                params.put("start", String.valueOf(prometheusReqBO.getStart()));
            }
            if(prometheusReqBO.getEnd()!=null) {
                params.put("end", String.valueOf(prometheusReqBO.getEnd()));
            }
            if(prometheusReqBO.getTime()!=null) {
                params.put("time", String.valueOf(prometheusReqBO.getTime()));
            }
            String resultJsonStr = HttpFluentUtil.post(url).bodyForm(params).asString();
            log.info("resultJsonStr is {}，params is {}", resultJsonStr, JSON.toJSONString(params));
            return resultJsonStr;
        } catch (Exception e) {
            log.error("apm index query error,", e);
            throw new RuntimeException(e);
        }
    }

    @Override
    public <T> T query(PrometheusReqBO prometheusReqBO, Class<T> clazz) {
        String responseStr = this.query(prometheusReqBO);
        if(responseStr == null) {
            return null;
        }
        return JSON.parseObject(responseStr,clazz);
    }
}
