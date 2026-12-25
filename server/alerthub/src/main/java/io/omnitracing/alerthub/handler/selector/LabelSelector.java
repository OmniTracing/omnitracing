package io.omnitracing.alerthub.handler.selector;

import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.MatchCondition;

import java.util.List;
import java.util.Map;

public interface LabelSelector {

    /**
     * 默认的最近匹配条数上限, 业务场景遵循"最近匹配原则": 只需要从大量候选活跃故障中取最近的若干条做进一步处理,
     * PS: 没必要加载全部详情, 避免序列化爆炸
     */
    int DEFAULT_SELECT_LIMIT = 5;

    /**
     * equality-based selector
     *  - select by equals attrs and labels
     * @return active incidents
     */
    default List<ActiveIncident> doSelect(Long groupId, Map<String, String> attrs, Map<String, String> labels) {
        return doSelect(groupId, attrs, labels, DEFAULT_SELECT_LIMIT);
    }

    List<ActiveIncident> doSelect(Long groupId, Map<String, String> attrs, Map<String, String> labels, int limit);

    List<ActiveIncident> doSelect(Long groupId, List<MatchCondition[]> compositeConditions);

}
