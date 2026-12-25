package io.omnitracing.alerthub.handler.selector;

import com.google.common.collect.Sets;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.ActiveIncident;
import io.omnitracing.alerthub.cache.object.MatchCondition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Stream;

import static java.util.stream.Collectors.toList;
import static org.springframework.util.CollectionUtils.isEmpty;

@Component
public class DefaultLabelSelector implements LabelSelector {

    private static final Logger log = LoggerFactory.getLogger(DefaultLabelSelector.class);

    private final CacheManager cacheManager;

    public DefaultLabelSelector(CacheManager cacheManager) {
        this.cacheManager = cacheManager;
    }

    @Override
    public List<ActiveIncident> doSelect(Long gid, Map<String, String> attrs, Map<String, String> labels, int limit) {
        Set<String> iset = Sets.newHashSet();
        if (!isEmpty(labels)) {
            // 属性重叠度较高 (如 severity), 先通过 label 筛选
            iset = intersection(gid, iset, labels, cacheManager::findIncidentByLabel);
            if (isEmpty(iset)) {
                return Collections.emptyList();
            }
        }

        if (!isEmpty(attrs)) {
            iset = intersection(gid, iset, attrs, cacheManager::findIncidentByAttr);
        }

        Set<String> pickedIds = cacheManager.pickRecentIncidentIds(gid, iset, limit);
        List<ActiveIncident> matched = new ArrayList<>();
        cacheManager.getIncidentCacheInfos(gid, pickedIds).forEach((k, v) -> {
            if (v != null) {
                matched.add(v);
            }
        });

        return matched;
    }

    interface TriFunction<T, U, V, R> {
        R apply(T t, U u, V v);
    }

    private Set<String> intersection(Long groupId,
                                     Set<String> initial,
                                     Map<String, String> entries,
                                     TriFunction<Long, String, String, Set<String>> findIncidentFunction) {
        if (entries == null || entries.isEmpty()) {
            return initial;
        }

        List<Set<String>> buckets = new ArrayList<>(entries.size() + 1);
        if (!isEmpty(initial)) {
            buckets.add(initial);
        }
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            Set<String> ids = findIncidentFunction.apply(groupId, entry.getKey(), entry.getValue());
            if (isEmpty(ids)) {
                return Collections.emptySet();
            }
            buckets.add(ids);
        }

        if (buckets.isEmpty()) {
            return Collections.emptySet();
        }

        buckets.sort(Comparator.comparingInt(Set::size));

        Set<String> acc = new HashSet<>(buckets.get(0));
        for (int i = 1; i < buckets.size(); i++) {
            Set<String> next = buckets.get(i);
            Sets.SetView<String> view = Sets.intersection(acc, next);
            if (view.isEmpty()) {
                return Collections.emptySet();
            }
            acc = view.immutableCopy();
        }
        return acc;
    }

    @Override
    public List<ActiveIncident> doSelect(Long groupId, List<MatchCondition[]> compositeConditions) {
        List<ActiveIncident> result = new ArrayList<>();
        for (MatchCondition[] andExp : compositeConditions) {
            // TODO 优化点: 逐个 condition 匹配查询 可以进行短路, 避免不必要的查询范围,
            //  另一方面看是否可以先对条件排个序, 比较冷门的key先判定, 比如"严重程度这个匹配条件, 如果先判定必然要处理大量结果, 而且结果很可能是 true, 不划算
            final Set<String> unionSet = Sets.newHashSet();

            // 查询所有符合条件的故障
//            Map<String, List<String>> matchKeyGroup = Arrays.stream(andExp)
//                    .map(MatchCondition::getKey)
//                    .collect(groupingBy(s -> s.startsWith("labels.") ? "labels" : "attrs"));
//            List<String> attr_keys = matchKeyGroup.get("attrs");
//            List<String> label_keys = matchKeyGroup.get("labels");

//            if (attr_keys != null) {
//                for (String attr_key : attr_keys) {
//                    unionSet.addAll(cacheManager.loadAttrValues(groupId, attr_key));
//                }
//            }
//            if (label_keys != null) {
//                for (String label_key : label_keys) {
//                    unionSet.addAll(cacheManager.loadLabelValues(groupId, label_key));
//                }
//            }

            Stream.of(andExp).map(MatchCondition::getKey).forEach(k -> {
                if (k.startsWith("labels.")) {
                    unionSet.addAll(cacheManager.loadLabelValues(groupId, k));
                } else {
                    unionSet.addAll(cacheManager.loadAttrValues(groupId, k));
                }
            });

            List<ActiveIncident> select =
                    cacheManager.getIncidentCacheInfos(groupId, unionSet).values().stream()
                            .filter(Objects::nonNull)
                            .filter(inc -> inc.matches(andExp))
                            .collect(toList());

            result.addAll(select);
        }

        return result;
    }

}