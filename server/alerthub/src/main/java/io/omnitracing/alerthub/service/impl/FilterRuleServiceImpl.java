package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import io.omnitracing.alerthub.cache.CacheManager;
import io.omnitracing.alerthub.cache.object.*;
import io.omnitracing.alerthub.repository.domain.*;
import io.omnitracing.alerthub.repository.mapper.*;
import io.omnitracing.alerthub.service.FilterRuleService;
import io.omnitracing.alerthub.service.SilenceRulePeriodService;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.exception.ErrorCode;
import io.omnitracing.alerthub.util.UserUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;

import static java.util.stream.Collectors.groupingBy;
import static java.util.stream.Collectors.toList;
import static org.apache.commons.lang3.StringUtils.isBlank;
import static org.apache.commons.lang3.StringUtils.isNotBlank;
import static org.springframework.util.CollectionUtils.isEmpty;

@Service
public class FilterRuleServiceImpl implements FilterRuleService {

    private static final Logger log = LoggerFactory.getLogger(FilterRuleServiceImpl.class);

    private final BizGroupMapper bizGroupMapper;

    private final GroupRuleMapper groupRuleMapper;

    private final FlappingRuleMapper flappingRuleMapper;

    private final InhibitRuleMapper inhibitRuleMapper;

    private final SilenceRuleMapper silenceRuleMapper;

    private final SilenceRulePeriodService silenceRulePeriodService;

    private final CacheManager cacheManager;

    public FilterRuleServiceImpl(BizGroupMapper bizGroupMapper,
                                 GroupRuleMapper groupRuleMapper,
                                 FlappingRuleMapper flappingRuleMapper,
                                 InhibitRuleMapper inhibitRuleMapper,
                                 SilenceRuleMapper silenceRuleMapper,
                                 SilenceRulePeriodService silenceRulePeriodService,
                                 @Lazy CacheManager cacheManager) {
        this.bizGroupMapper = bizGroupMapper;
        this.groupRuleMapper = groupRuleMapper;
        this.flappingRuleMapper = flappingRuleMapper;
        this.inhibitRuleMapper = inhibitRuleMapper;
        this.silenceRuleMapper = silenceRuleMapper;
        this.silenceRulePeriodService = silenceRulePeriodService;

        this.cacheManager = cacheManager;
    }

    public GroupRuleConfig queryGroupRule(long groupId) throws BizException {
        validateGroupId(groupId);

        GroupRulePO rulePO = groupRuleMapper.findGroupRule(groupId);
        if (rulePO == null) {
            return GroupRuleConfig.DEFAULT;
        }

        GroupRuleConfig config = new GroupRuleConfig();
        config.setId(rulePO.getId());
        config.setGroupId(groupId);
        config.setTimeWindow(rulePO.getTimeWindow());
        config.setStormThreshold(rulePO.getStormThreshold());
        config.setMode(rulePO.getMode());

        // 二维数组 attr1, attr2, labels.key1 | labels.key1, labels.key2 | attr3, labels.key3
        // 移除不合法值, 如 attr1, attr2 | , | attr3, labels.key3
        if ("r".equals(config.getMode())) {
            config.setEquals(convertEqualsStrToList(rulePO.getEquals()));
        }

        return config;
    }

    public void updateGroupRule(GroupRuleConfig config) throws BizException {
        final long groupId = config.getGroupId();
        validateGroupId(groupId);

        GroupRulePO entity = Optional.ofNullable(groupRuleMapper.findGroupRule(groupId))
                .orElse(new GroupRulePO());

        entity.setGroupId(groupId);
        entity.setMode(config.getMode());

        if ("r".equals(config.getMode()) && config.getEquals() != null && !config.getEquals().isEmpty()) {
            entity.setEquals(convertEqualsListToString(config.getEquals()));
            entity.setTimeWindow(config.getTimeWindow());
            entity.setStormThreshold(config.getStormThreshold());
        }

        try {
            int effectRows = entity.getId() == null ? groupRuleMapper.insert(entity) : groupRuleMapper.updateById(entity);
            if (effectRows > 0) {
                cacheManager.invalidGroupRuleCache(groupId, true);
            }
        } catch (Exception e) {
            log.error("Update group rule error, rule = " + JsonUtils.toString(config), e);
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    private String convertEqualsListToString(List<String[]> equals) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < equals.size(); i++) {
            String[] row = equals.get(i);
            for (int j = 0; j < row.length; j++) {
                sb.append(row[j]);
                if (j < row.length - 1) {
                    sb.append(",");
                }
            }
            if (i < equals.size() - 1) {
                sb.append("|");
            }
        }
        return sb.toString();
    }

    private List<String[]> convertEqualsStrToList(String equalsStr) {
        if (isBlank(equalsStr)) {
            return new ArrayList<>(0);
        }
        String[] rows = equalsStr.split("\\s*\\|\\s*");
        List<String[]> result = new ArrayList<>();
        for (String row : rows) {
            String[] columns = Arrays.stream(row.split("\\s*,\\s*"))
                    .filter(column -> !column.isEmpty())
                    .toArray(String[]::new);
            if (columns.length > 0) {
                result.add(columns);
            }
        }
        return result;
    }

    @Override
    public FlappingRuleConfig queryFlappingRule(long groupId) throws BizException {
        validateGroupId(groupId);
        FlappingRulePO rulePO = flappingRuleMapper.selectOne(new LambdaQueryWrapper<FlappingRulePO>()
                .eq(FlappingRulePO::getGroupId, groupId));
        if (rulePO == null) {
            FlappingRuleConfig config = FlappingRuleConfig.DEFAULT;
            config.setGroupId(groupId);
            return config;
        }
        return new FlappingRuleConfig(groupId, rulePO.getInMinutes(), rulePO.getMaxChanges(), rulePO.getMuteMinutes());
    }

    @Override
    public void updateFlappingRule(FlappingRuleConfig config) throws BizException {
        final long groupId = config.getGroupId();
        validateGroupId(groupId);

        FlappingRulePO entity = Optional.ofNullable(flappingRuleMapper.selectOne(new LambdaQueryWrapper<FlappingRulePO>()
                        .eq(FlappingRulePO::getGroupId, groupId)))
                .orElse(new FlappingRulePO());

        entity.setGroupId(groupId);
        entity.setInMinutes(config.getInMinutes());
        entity.setMaxChanges(config.getMaxChanges());
        entity.setMuteMinutes(config.getMuteMinutes());

        try {
            int effectRows = entity.getId() == null ? flappingRuleMapper.insert(entity) : flappingRuleMapper.updateById(entity);
            if (effectRows > 0) {
                cacheManager.invalidFlappingRuleCache(groupId, true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    @Override
    public List<InhibitRuleConfig> queryInhibitRules(long groupId) throws BizException {
        validateGroupId(groupId);

        List<InhibitRulePO> rulePOList = inhibitRuleMapper.selectList(new LambdaQueryWrapper<InhibitRulePO>()
                .eq(InhibitRulePO::getGroupId, groupId)
                .orderByAsc(InhibitRulePO::getStatus));
        if (isEmpty(rulePOList)) {
            return Collections.emptyList();
        }

        return rulePOList.stream().map(po -> {
            InhibitRuleConfig config = new InhibitRuleConfig();
            config.setId(po.getId());
            config.setGroupId(po.getGroupId());
            config.setRuleName(po.getRuleName());
            config.setDescription(po.getDescription());
            config.setStatus(po.getStatus());
            if (isNotBlank(po.getTargetFilter())) {
                config.setTargetFilters(JsonUtils.toObject(po.getTargetFilter(), new TypeReference<List<MatchCondition[]>>() {}));
            }
            if (isNotBlank(po.getSourceFilter())) {
                config.setSourceFilters(JsonUtils.toObject(po.getSourceFilter(), new TypeReference<List<MatchCondition[]>>() {}));
            }
            // 聚合属性, 二维数组 title, severity, labels.key1 (属性枚举: title, description, severity)
            if (isNotBlank(po.getEquals())) {
                config.setEquals(po.getEquals().split(","));
            }

            config.setLastUpdateTime(po.getUpdateAt().getTime());
            config.setLastUpdateUser(po.getUpdateBy());

            return config;
        }).collect(toList());
    }

    @Override
    public void insertInhibitRule(InhibitRuleConfig config) throws BizException {
        validateInhibitRuleConfig(config);

        InhibitRulePO entity = createInhibitRuleEntity(config);
        String uid = UserUtil.getUsername();
        if (isNotBlank(uid)) {
            entity.setCreateBy(uid);
            entity.setUpdateBy(uid);
        }
        try {
            int effectRows = inhibitRuleMapper.insert(entity);
            if (effectRows > 0) {
                cacheManager.invalidInhibitRuleCache(config.getGroupId(), true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    @Override
    public void deleteInhibitRule(Long ruleId) throws BizException {
        if (ruleId == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + ruleId);
        }
        try {
            inhibitRuleMapper.deleteById(ruleId);
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    @Override
    public void updateInhibitRule(InhibitRuleConfig config) throws BizException {
        long rid = config.getId();
        if (rid == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + rid);
        }

        InhibitRulePO entity = inhibitRuleMapper.selectById(rid);
        String uid = UserUtil.getUsername();
        if (isNotBlank(uid)) {
            entity.setUpdateBy(uid);
        }
        if (entity == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "flapping rule not found with id " + rid);
        }

        validateInhibitRuleConfig(config);

        updateInhibitRuleEntity(entity, config);

        try {
            int effectRows = inhibitRuleMapper.updateById(entity);
            if (effectRows > 0) {
                cacheManager.invalidFlappingRuleCache(config.getGroupId(), true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    private void validateInhibitRuleConfig(InhibitRuleConfig config) throws BizException {
        validateGroupId(config.getGroupId());
        if (isBlank(config.getRuleName()) || config.getRuleName().length() > 255) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "rule name larger than 255 character");
        }
        if (isNotBlank(config.getDescription()) && config.getDescription().length() > 255) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "description larger than 255 character");
        }
        if (isEmpty(config.getTargetFilters())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'target' filters should not be null");
        }
        if (isEmpty(config.getSourceFilters())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'source' filters should not be null");
        }
        if (config.getEquals() == null || config.getEquals().length == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'equals' should not be null");
        }
    }

    private InhibitRulePO createInhibitRuleEntity(InhibitRuleConfig config) {
        InhibitRulePO entity = new InhibitRulePO();
        entity.setGroupId(config.getGroupId());
        updateInhibitRuleEntity(entity, config);

        return entity;
    }

    private void updateInhibitRuleEntity(InhibitRulePO entity, InhibitRuleConfig config) {
        entity.setRuleName(config.getRuleName());
        entity.setDescription(config.getDescription());
        entity.setStatus(config.getStatus());
        entity.setTargetFilter(JsonUtils.toString(config.getTargetFilters()));
        entity.setSourceFilter(JsonUtils.toString(config.getSourceFilters()));

        if (config.getEquals() != null && config.getEquals().length > 0) {
            entity.setEquals(String.join(",", config.getEquals()));
        }
    }

    @Override
    public void updateInhibitRuleStatus(long ruleId, boolean enable) throws BizException {
        if (ruleId == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + ruleId);
        }

        InhibitRulePO entity = inhibitRuleMapper.selectById(ruleId);
        if (entity == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "inhibit rule not found with id " + ruleId);
        }

        entity.setStatus(enable ? 1 : 0);
        try {
            int effectRows = inhibitRuleMapper.updateById(entity);
            if (effectRows > 0) {
                cacheManager.invalidInhibitRuleCache(entity.getGroupId(), true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    @Override
    public void insertSilenceRule(SilenceRuleConfig config) throws BizException {
        validateGroupId(config.getGroupId());
        if (isBlank(config.getRuleName()) || config.getRuleName().length() > 255) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'ruleName' should not be null or larger than 255 character");
        }
        if (isEmpty(config.getFilters())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'filters' should not be null");
        }
        if (config.getMode() == SilenceRuleConfig.PERIOD_MODE && isEmpty(config.getPeriodWindow())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'periodWindow' should not be null");
        }

        SilenceRulePO entity = new SilenceRulePO();
        entity.setGroupId(config.getGroupId());
        entity.setRuleName(config.getRuleName());
        entity.setDescription(config.getDescription());
        entity.setMode(config.getMode());
        entity.setStatus(SilenceRuleConfig.DISABLED_STATUS);
        entity.setFilters(JsonUtils.toString(config.getFilters()));

        if (config.getMode() == SilenceRuleConfig.SINGLE_MODE) {
            entity.setStartTime(config.getStartTime());
            entity.setEndTime(config.getEndTime());
        }

        String uid = UserUtil.getUsername();
        if (isNotBlank(uid)) {
            entity.setCreateBy(uid);
            entity.setUpdateBy(uid);
        }

        try {
            int effectRows = silenceRuleMapper.insert(entity);
            if (effectRows > 0) {
                if (config.getMode() == SilenceRuleConfig.PERIOD_MODE) {
                    List<SilenceRulePeriodPO> periodWindows = buildSilenceRulePeriodList(config, entity);
                    this.silenceRulePeriodService.saveBatch(periodWindows, 20);
                }

                cacheManager.invalidSilenceRuleCache(config.getGroupId(), true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }

    }

    @Override
    public void deleteSilenceRule(Long ruleId) throws BizException {
        if (ruleId == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + ruleId);
        }
        try {
            silenceRuleMapper.deleteById(ruleId);
            silenceRulePeriodService.remove(new LambdaQueryWrapper<SilenceRulePeriodPO>().eq(SilenceRulePeriodPO::getTimeFilterId, ruleId));
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }

    }

    @Override
    public List<SilenceRuleConfig> querySilenceRules(long groupId) throws BizException {
        validateGroupId(groupId);

        List<SilenceRulePO> rules = this.silenceRuleMapper.selectList(new LambdaQueryWrapper<SilenceRulePO>()
                .eq(SilenceRulePO::getGroupId, groupId)
                .orderByAsc(SilenceRulePO::getUpdateAt));

        if (isEmpty(rules)) {
            return Collections.emptyList();
        }

        List<SilenceRulePeriodPO> periodFilterWindows =
                this.silenceRulePeriodService.getBaseMapper().selectList(new LambdaQueryWrapper<SilenceRulePeriodPO>()
                        .in(SilenceRulePeriodPO::getTimeFilterId, rules.stream().map(SilenceRulePO::getId).collect(toList())));
        Map<Long, List<SilenceRulePeriodPO>> groupedFilters = periodFilterWindows.stream().collect(
                groupingBy(SilenceRulePeriodPO::getTimeFilterId, toList()));

        List<SilenceRuleConfig> result = new ArrayList<>();
        for (SilenceRulePO rule : rules) {
            try {
                SilenceRuleConfig rcr = new SilenceRuleConfig();
                rcr.setId(rule.getId());
                rcr.setGroupId(rule.getGroupId());
                rcr.setMode(rule.getMode());
                rcr.setStatus(rule.getStatus());
                rcr.setRuleName(rule.getRuleName());
                rcr.setDescription(rule.getDescription());
                rcr.setFilters(JsonUtils.toObject(rule.getFilters(), new TypeReference<List<MatchCondition[]>>() {}));

                rcr.setStartTime(rule.getStartTime());
                rcr.setEndTime(rule.getEndTime());

                List<SilenceRulePeriodPO> periodWindowFilters =  groupedFilters.get(rule.getId());
                if (!isEmpty(periodWindowFilters)) {
                    rcr.setPeriodWindow(buildPeriodWindow(periodWindowFilters));
                }

//                switch(rule.getMode())
//                {
//                    case SilenceRuleConfig.PERIOD_MODE:
//                        // 周期静默模式, 构造filters
//                        List<SilenceRulePeriodPO> periodWindowFilters =  groupedFilters.get(rule.getId());
//                        if (!isEmpty(periodWindowFilters)) {
//                            rcr.setPeriodWindow(buildPeriodWindow(periodWindowFilters));
//                        }
//                        break;
//                    case SilenceRuleConfig.SINGLE_MODE:
//                    default:
//                        rcr.setStartTime(rule.getStartTime());
//                        rcr.setEndTime(rule.getEndTime());
//                        break;
//                }

                rcr.setLastUpdateTime(rule.getUpdateAt().getTime());
                rcr.setLastUpdateUser(rule.getUpdateBy());

                result.add(rcr);
            } catch (Exception e) {
                log.error("Process SilenceRuleConfig failed, " + JsonUtils.toString(rule), e);
            }
        }

        return result;
    }

    private List<PeriodWindow> buildPeriodWindow(List<SilenceRulePeriodPO> periodWindowFilters) {
        return periodWindowFilters.stream()
                .filter(window -> PeriodWindow.isValidTime(window.getStart()) && PeriodWindow.isValidTime(window.getEnd()))
                .map(window -> {
//                    int[] days = new int[7];
//                    Arrays.fill(days, 0);
                    List<Integer> days = new ArrayList<>(7);

                    String weekdays = window.getRepeatWeekday();
                    if (isNotBlank(weekdays)) {
                        for (String weekday : weekdays.split(",")) {
                            try {
                                int d = Integer.parseInt(weekday.trim());
//                                if (d > 0 && d <= 7) {
//                                    days[d - 1] = 1;
//                                }
                                days.add(d);
                            } catch (NumberFormatException e) {
                                log.error("Parse weekday failed, " + weekday, e);
                            }
                        }
                    }
                    return new PeriodWindow(days.stream().mapToInt(Integer::intValue).toArray(), window.getStart().trim(), window.getEnd().trim());
                }).collect(toList());
    }

    @Override
    public void updateSilenceRule(SilenceRuleConfig config) throws BizException {
        Long rid = config.getId();
        if (Objects.isNull(rid) || rid == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + rid);
        }

        SilenceRulePO entity = silenceRuleMapper.selectById(rid);
        if (entity == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "silence rule not found with id " + rid);
        }

        validateGroupId(config.getGroupId());
        if (isBlank(config.getRuleName()) || config.getRuleName().length() > 255) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'ruleName' should not be null or larger than 255 character");
        }
        if (isEmpty(config.getFilters())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'filters' should not be null");
        }
        if (config.getMode() == SilenceRuleConfig.PERIOD_MODE && isEmpty(config.getPeriodWindow())) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'periodWindow' should not be null");
        }

        entity.setRuleName(config.getRuleName());
        entity.setDescription(config.getDescription());
        entity.setMode(config.getMode());
        entity.setFilters(JsonUtils.toString(config.getFilters()));

        if (config.getMode() == SilenceRuleConfig.SINGLE_MODE) {
            entity.setStartTime(config.getStartTime());
            entity.setEndTime(config.getEndTime());
        }

        String uid = UserUtil.getUsername();
        if (isNotBlank(uid)) {
            entity.setUpdateBy(uid);
        }

        try {
            int effectRows = silenceRuleMapper.updateById(entity);
            if (effectRows > 0) {
                if (config.getMode() == SilenceRuleConfig.PERIOD_MODE) {
                    List<SilenceRulePeriodPO> periodWindows = buildSilenceRulePeriodList(config, entity);
                    this.silenceRulePeriodService.remove(
                            new LambdaQueryWrapper<SilenceRulePeriodPO>().eq(SilenceRulePeriodPO::getTimeFilterId, entity.getId()));
                    this.silenceRulePeriodService.saveBatch(periodWindows, 20);
                }

                cacheManager.invalidSilenceRuleCache(config.getGroupId(), true);
            }
        }
        catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }
    }

    private List<SilenceRulePeriodPO> buildSilenceRulePeriodList(SilenceRuleConfig config, SilenceRulePO entity) {
        List<SilenceRulePeriodPO> result = new ArrayList<>();
        for (PeriodWindow window : config.getPeriodWindow()) {
            SilenceRulePeriodPO period = new SilenceRulePeriodPO();
            period.setTimeFilterId(entity.getId());
            period.setStart(window.getStart());
            period.setEnd(window.getEnd());
            period.setRepeatWeekday(
                    String.join(",", Arrays.stream(window.getDays()).boxed().map(String::valueOf).toArray(String[]::new)));
            result.add(period);
        }
        return result;
    }

    @Override
    public void updateSilenceRuleStatus(long ruleId, boolean enable) throws BizException {
        if (ruleId == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "invalid ruleId, " + ruleId);
        }

        SilenceRulePO entity = silenceRuleMapper.selectById(ruleId);
        if (entity == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "silence rule not found with id " + ruleId);
        }

        entity.setStatus(enable ? SilenceRuleConfig.ENABLE_STATUS : SilenceRuleConfig.DISABLED_STATUS);
        try {
            int effectRows = silenceRuleMapper.updateById(entity);
            if (effectRows > 0) {
                cacheManager.invalidSilenceRuleCache(entity.getGroupId(), true);
            }
        } catch (Exception e) {
            throw new BizException(ErrorCode.SERVER_INTERNAL_ERROR, "retry later");
        }

    }

    private void validateGroupId(long groupId) throws BizException {
        if (groupId == 0) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "param 'groupId' is invalid");
        }
        BizGroupPO group = bizGroupMapper.selectById(groupId);
        if (group == null) {
            throw new BizException(ErrorCode.INVALID_API_PARAMETER, "group is not exists");
        }
    }

}
