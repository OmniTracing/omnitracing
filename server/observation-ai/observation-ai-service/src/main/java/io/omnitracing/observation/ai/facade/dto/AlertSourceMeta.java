package io.omnitracing.observation.ai.facade.dto;

import io.omnitracing.observation.ai.facade.enums.AlertEntryEnum;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 告警源元信息,传给 {@code AlertSourceAdapter} 用于选择具体归一化器。
 *
 * @since M1.2 (Story 135358488 模块 C)
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class AlertSourceMeta implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 入口类型
     * @see AlertEntryEnum
     */
    private String entry;

    /**
     * 来源标识
     */
    private String source;

    /**
     * 接收时间(epoch millis)。
     */
    private Long receivedAt;

}
