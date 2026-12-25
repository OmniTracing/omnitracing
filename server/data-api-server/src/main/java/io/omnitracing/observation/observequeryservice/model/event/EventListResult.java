package io.omnitracing.observation.observequeryservice.model.event;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 事件查询结果模型
 * 仅保留 list、total、page、page_size、total_pages 五个字段
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EventListResult {

    private List<Object> list;
    private Integer total;
    private Integer page;
    private Integer pageSize;
    private Integer totalPages;
}
