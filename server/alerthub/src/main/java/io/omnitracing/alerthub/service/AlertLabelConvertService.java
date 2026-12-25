package io.omnitracing.alerthub.service;

import java.util.Map;

/**
 * @date 2026/2/24
 * @description 告警标签转换器服务
 */
public interface AlertLabelConvertService {

    /**
     * 根据告警回调内容 填充字段内容
     *
     * @param labels
     * @param body
     */
    void filledLabelsByAlertBody(Map<String, String> labels, String body, Class handleClass);
}
