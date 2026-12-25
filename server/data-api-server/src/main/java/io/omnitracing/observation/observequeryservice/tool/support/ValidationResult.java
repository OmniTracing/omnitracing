package io.omnitracing.observation.observequeryservice.tool.support;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 查询安全校验结果
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ValidationResult {

    private boolean valid;
    private String reason;
    private String suggestion;
    private int clampedLimit;

    public static ValidationResult pass(int clampedLimit) {
        return ValidationResult.builder()
                .valid(true)
                .clampedLimit(clampedLimit)
                .build();
    }

    public static ValidationResult reject(String reason, String suggestion) {
        return ValidationResult.builder()
                .valid(false)
                .reason(reason)
                .suggestion(suggestion)
                .build();
    }
}
