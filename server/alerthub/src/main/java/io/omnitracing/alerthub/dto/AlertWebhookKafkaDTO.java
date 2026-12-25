package io.omnitracing.alerthub.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * @create 2025/9/1 17:51
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AlertWebhookKafkaDTO implements Serializable {

    /**
     * webhook key
     */
    private String key;

    /**
     * webhook来源, 自定义、promethues等
     */
    private String source;

    /**
     * body
     */
    private String body;

}
