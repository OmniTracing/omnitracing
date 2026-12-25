package io.omnitracing.alerthub.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.google.common.collect.Sets;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.util.transform.TransformException;
import io.omnitracing.alerthub.StatusEnum;
import io.omnitracing.alerthub.cache.CacheKey;
import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.common.bo.req.AlertNotifyReqBO;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.*;
import io.omnitracing.alerthub.config.ApolloApplicationConfig;
import io.omnitracing.alerthub.config.exception.BusinessException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.repository.domain.AlertStrategyConfigPO;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import io.omnitracing.alerthub.repository.mapper.AlertTemplateMapper;
import io.omnitracing.alerthub.service.*;
import io.omnitracing.alerthub.util.AssertUtils;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.util.UserUtil;
import io.omnitracing.alerthub.web.controller.req.AlertTemplateReqVO;
import io.omnitracing.alerthub.web.controller.resp.*;
import io.omnitracing.alerthub.util.BeanConvertUtils;
import io.omnitracing.alerthub.util.DateUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBucket;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.redisson.codec.JsonJacksonCodec;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * @create 2023/12/27 12:45
 * @description
 */
@Service
@Slf4j
public class AlertTemplateServiceImpl implements AlertTemplateService {

    @Autowired
    private AlertTemplateMapper alterTemplateMapper;
    @Autowired
    private AlertStrategyConfigService alertStrategyConfigService;
    @Resource
    private RedissonClient redisson;
    @Autowired
    private UserGroupMemberService userGroupMemberService;
    @Autowired
    private BusiGroupMemberService busiGroupMemberService;
    @Autowired
    private AlertNotifyService alertNotifyService;
    @Autowired
    private ApolloApplicationConfig apolloApplicationConfig;
    @Autowired
    private HelpService helpService;

    private final Integer KEY_VALUE_LENGTH = 2;

    private final String OMIT_SIGNAL = "...";
    private final String USE_TIME_PER_DAY = "%s次/天";
    private final String EACH_LINE_TEMPLATE_SPLIT = ":";
    private final String BLACK_COLOR = "black";
    private final String FONT_COLOR_PATTERN = "<font\\s+color=([^>]+)>.*?</font>";
    private final String FONT_BODY_PATTERN = "<font\\s+color=[^>]+>(.*?)</font>";
    private final String EACH_LINE_TEMPLATE = ">**%s**"+EACH_LINE_TEMPLATE_SPLIT+" %s";


    @Override
    public AlertTemplatePO queryByTemplateId(Long id) {
        RBucket<AlertTemplatePO> templatePORBucket = redisson.getBucket(CacheKey.TEMPLATE_INFO_CACHE.format(String.valueOf(id)), JsonJacksonCodec.INSTANCE);
        AlertTemplatePO alertTemplatePO = templatePORBucket.get();
        if (alertTemplatePO != null) {
            return alertTemplatePO;
        }
        alertTemplatePO = alterTemplateMapper.selectById(id);
        if (alertTemplatePO != null) {
            templatePORBucket.set(alertTemplatePO, 30, TimeUnit.MINUTES);
        }
        return alertTemplatePO;
    }

    @Override
    public List<AlertTemplatePO> queryByProjectId(Integer projectId) {
        if (projectId == null) {
            return Collections.emptyList();
        }
        return alterTemplateMapper.queryTemplateByProjectId(projectId, apolloApplicationConfig.getCommonTemplateProjectId());
    }

    @Override
    public Long addOne(AlertTemplatePO alertTemplatePO) {
        AssertUtils.isNotBlank(alertTemplatePO.getTemplateName(), "模版名称不能为空");
        AssertUtils.isNotBlank(alertTemplatePO.getTransformRule(), "模版内容不能为空");

        RLock lock = redisson.getLock(CacheKey.TEMPLATE_ADD_LOCK.format(alertTemplatePO.getTemplateName()));
        try {
            lock.lock(3, TimeUnit.SECONDS);
            int count = alterTemplateMapper.selectCount(new LambdaQueryWrapper<AlertTemplatePO>()
                    .eq(AlertTemplatePO::getTemplateName, alertTemplatePO.getTemplateName()));
            AssertUtils.isTrue(count == 0, "模版名称已存在");

            String currentUser = UserUtil.getUsername();
            Date currentDate = new Date();
            alertTemplatePO.setCreateBy(currentUser);
            alertTemplatePO.setUpdateBy(currentUser);
            alertTemplatePO.setCreateAt(currentDate);
            alertTemplatePO.setUpdateAt(currentDate);
            alertTemplatePO.setProjectIds(JsonUtils.toString(Arrays.asList(UserUtil.getProjectId())));
            alterTemplateMapper.insert(alertTemplatePO);
            return alertTemplatePO.getId();
        }  finally {
            lock.unlock();
        }
    }

    @Override
    public boolean updateOneById(AlertTemplatePO alertTemplatePO) {
        AssertUtils.isNotNull(alertTemplatePO.getId(), "模版id异常");
        AssertUtils.isNotBlank(alertTemplatePO.getTemplateName(), "模版名称不能为空");
        AssertUtils.isNotBlank(alertTemplatePO.getTransformRule(), "模版内容不能为空");

        RLock lock = redisson.getLock(CacheKey.TEMPLATE_UPDATE_LOCK.format(String.valueOf(alertTemplatePO.getId())));
        try {
            lock.lock(3, TimeUnit.SECONDS);
            int count = alterTemplateMapper.selectCount(new LambdaQueryWrapper<AlertTemplatePO>()
                    .eq(AlertTemplatePO::getTemplateName, alertTemplatePO.getTemplateName())
                    .ne(AlertTemplatePO::getId, alertTemplatePO.getId()));

            AssertUtils.isTrue(count == 0 , "模版名称已存在");

            alertTemplatePO.setUpdateAt(new Date());
            alertTemplatePO.setUpdateBy(UserUtil.getUsername());
            alterTemplateMapper.updateById(alertTemplatePO);
            return this.deleteTemplateCache(alertTemplatePO.getId());
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void incrTemplateUseTime(Long templateId) {
        try {
            if (templateId == null || templateId <= 0) {
                return;
            }
            SimpleDateFormat df = new SimpleDateFormat("yyyyMMdd");
            String dayStr = df.format(new Date());
            RAtomicLong useTime = redisson.getAtomicLong(CacheKey.TEMPLATE_USE_TIME.format(String.valueOf(templateId), dayStr));
            useTime.incrementAndGet();
            useTime.expire(1, TimeUnit.DAYS);
        } catch (Exception e) {
            log.error("record template error,", e);
        }
    }


    @Override
    public AlertTemplateRespVO detail(AlertTemplateReqVO alertTemplateReqVO) {
        AlertTemplatePO alertTemplatePO = alterTemplateMapper.selectById(alertTemplateReqVO.getId());
        AssertUtils.isNotNull(alertTemplatePO, "模版id异常");
        AlertTemplateRespVO respVO = BeanConvertUtils.convert(alertTemplatePO, AlertTemplateRespVO.class);
        if (AlertTemplateEditTypeEnum.VISUALIZATION.getCode().equals(alertTemplatePO.getEditType())) {
            respVO.setAlertTemplateVisualizationRespVO(this.getAlertTemplateVisualizationDetail(alertTemplatePO.getTransformRule()));
        }
        return respVO;
    }

    @Override
    public BasePageData<AlertTemplateRespVO> list(AlertTemplateReqVO alertTemplateReqVO) {
        String username = UserUtil.getUsername();
        List<Long> bizGroupIdList = busiGroupMemberService.queryBizGroupIdByUsername(username);
        if (CollectionUtils.isEmpty(bizGroupIdList)) {
            return BasePageData.emptyPage();
        }
        LambdaQueryWrapper<AlertTemplatePO> queryWrapper = new LambdaQueryWrapper();
        queryWrapper.select(AlertTemplatePO.class, info -> !info.getColumn().equals("transform_rule"));
        if (AlertTemplateQueryTypeEnum.MY_CREATE.getCode().equals(alertTemplateReqVO.getQueryType())) {
            queryWrapper.eq(AlertTemplatePO::getCreateBy, username);
        }
        if (StringUtils.isNotBlank(alertTemplateReqVO.getTemplateName())) {
            queryWrapper.like(AlertTemplatePO::getTemplateName, alertTemplateReqVO.getTemplateName());
        }
        queryWrapper.apply("JSON_CONTAINS(project_ids,CAST("+ UserUtil.getProjectId() +" AS JSON),'$')");
        queryWrapper.orderByDesc(AlertTemplatePO::getId);
        Page<AlertTemplatePO> templateList = alterTemplateMapper.selectPage(new Page<>(alertTemplateReqVO.getPageNo(), alertTemplateReqVO.getPageSize()), queryWrapper);
        if (templateList.getSize() == 0) {
            return BasePageData.emptyPage();
        }
        List<AlertTemplateRespVO> alertTemplateRespVOS = new ArrayList<>();
        for (AlertTemplatePO alertTemplatePO : templateList.getRecords()) {
            AlertTemplateRespVO alertTemplateRespVO = BeanConvertUtils.convert(alertTemplatePO, AlertTemplateRespVO.class);
            List<Integer> projectIds = JsonUtils.toList(alertTemplatePO.getProjectIds(), Integer.class);
            alertTemplateRespVO.setProjectIdList(projectIds);
            alertTemplateRespVO.setUpdateBy(alertTemplatePO.getUpdateBy());
            alertTemplateRespVO.setUpdateAt(DateUtil.formatDate(alertTemplatePO.getUpdateAt()));
            alertTemplateRespVO.setUseCount(getTemplateUseCount(alertTemplateRespVO.getId()));
            alertTemplateRespVOS.add(alertTemplateRespVO);
        }
        return new BasePageData(templateList.hasNext(), alertTemplateRespVOS, templateList.getTotal());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeOneById(long id) {
        List<AlertStrategyConfigPO> alertStrategyConfigPOList = alertStrategyConfigService.queryByTemplate(id);
        AssertUtils.isTrue(CollectionUtils.isEmpty(alertStrategyConfigPOList), "有策略在使用该模版，不能删除");
        alterTemplateMapper.deleteById(id);
        this.deleteTemplateCache(id);
        return true;
    }


    @Override
    public String buildTransformResult(AlertBodyGenerateReqBO alertBodyGenerateReqBO) {
        AlertTemplatePO alertTemplatePO = this.queryByTemplateId(alertBodyGenerateReqBO.getTemplateId());
        AssertUtils.isNotNull(alertTemplatePO, "alertTemplatePO is null,templateId:" + alertBodyGenerateReqBO.getTemplateId());
        Map<String, Object> contentMap = alertBodyGenerateReqBO.getContentMap();
        //底层模版根据不同告警类型填充告警header
        if (alertBodyGenerateReqBO.getNotifyType() != null) {
            contentMap.put(AlertDispatcherConstants.NOTIFY_TYPE, alertBodyGenerateReqBO.getNotifyType().name());
        }
        //这里是告警体内的参数
        return this.generateNotifyBody(contentMap, alertTemplatePO);
    }

    @Override
    public String buildTransformResultByRule(AlertTemplateReqVO alertTemplateReqVO) {
        // 添加脚本前置变量配置
        String preVariableRule = apolloApplicationConfig.getNotifyTemplatePreVariableRule() + "\n";
        String transformRule = preVariableRule + alertTemplateReqVO.getTransformRule();
        try {
            AssertUtils.isNotNull(alertTemplateReqVO.getTransformRule(), "transformRule不能为空");
            AssertUtils.isNotNull(alertTemplateReqVO.getTransformVal(), "transformVal不能为空");
            return String.valueOf(DataTransformer.evaluate(alertTemplateReqVO.getTransformVal(), transformRule, new HashMap<>())).trim();
        } catch (Exception e) {
            log.error("transformInput error:{} ,transformVal is {},transformRule is {}", e, alertTemplateReqVO.getTransformVal(), transformRule);
        }
        return null;
    }


    @Override
    public boolean mockNotify(AlertTemplateReqVO alertTemplateReqVO) {
        if (AlertTemplateEditTypeEnum.VISUALIZATION.getCode().equals(alertTemplateReqVO.getEditType())) {
            AssertUtils.isNotNull(alertTemplateReqVO.getVisualizationReq(),"可视化请求体参数异常");
            AlertTemplateEditReqVO editReq = alertTemplateReqVO.getVisualizationReq();
            String templateName = "**" + alertTemplateReqVO.getTemplateName() + "**";
            alertTemplateReqVO.setTransformRule(templateName + "\n" + this.convertToTemplateBody(editReq));
        }
        String content = this.buildTransformResultByRule(alertTemplateReqVO);
        AssertUtils.isNotNull(content, "脚本内容转换失败");
        AlertNotifyReqBO alertNotifyReqBO = new AlertNotifyReqBO();
        alertNotifyReqBO.setSingleChannelSet(Sets.newHashSet(AlertChannelEnum.SINGLE_WECHAT.getCode()));
        alertNotifyReqBO.setShowBtn(false);
        alertNotifyReqBO.setReceivers(Arrays.asList(UserUtil.getUsername()));
        alertNotifyReqBO.setIncidentId(UUID.randomUUID().toString());
        alertNotifyReqBO.setNotifyContent(content);
        alertNotifyReqBO.setRecordLog(false);
        alertNotifyReqBO.setTemplateId(-1L);
        alertNotifyReqBO.setSeverity(StatusEnum.INFO.getCode());
        alertNotifyService.pushAlertMsgToQueue(alertNotifyReqBO);
        return true;
    }

    @Override
    public List<SelectionItemVO> listVariables() {
        String innerTemplateVariableJson = apolloApplicationConfig.getAlertTemplateInnerVariableJson();
        List<SelectionItemVO> selectionItemVOS = helpService.labelKeys();
        selectionItemVOS.forEach(selectionItemVO -> selectionItemVO.setValue("$!" + selectionItemVO.getValue()));
        List<SelectionItemVO> innerTemplates = JsonUtils.toList(innerTemplateVariableJson, SelectionItemVO.class);
        innerTemplates.addAll(selectionItemVOS);
        return innerTemplates;
    }

    @Override
    public AlertTemplateVisualizationRespVO getTemplateProperties() {
        String preVariableJson = apolloApplicationConfig.getAlertTemplatePreVariableJson();
        String colors = apolloApplicationConfig.getAlertTemplateColors();
        List<AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem> preVariableTemplates = JsonUtils.toList(preVariableJson, AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem.class);
        AlertTemplateVisualizationRespVO alertTemplateVisualizationRespVO = new AlertTemplateVisualizationRespVO();
        alertTemplateVisualizationRespVO.setVariables(preVariableTemplates);
        alertTemplateVisualizationRespVO.setColors(JsonUtils.toList(colors, SelectionItemVO.class));
        alertTemplateVisualizationRespVO.setInnerVariables(this.listVariables());
        return alertTemplateVisualizationRespVO;
    }

    @Override
    public String convertToTemplateBody(AlertTemplateEditReqVO editReqVO) {
        List<AlertTemplateEditReqVO.EditItemReqVO> editReqList = editReqVO.getEditItemReqVOList();
        StringJoiner stringJoiner = new StringJoiner("\n");
        for (AlertTemplateEditReqVO.EditItemReqVO editItemReqVO : editReqList) {
            String eachLine;
            if ("black".equals(editItemReqVO.getColor())) {
                eachLine = String.format(EACH_LINE_TEMPLATE, editItemReqVO.getLabelKey(), editItemReqVO.getLabelValue());
            } else {
                String valueWithColor = "<font color=" + editItemReqVO.getColor() + ">" + editItemReqVO.getLabelValue() + "</font>";
                eachLine = String.format(EACH_LINE_TEMPLATE, editItemReqVO.getLabelKey(), valueWithColor);
            }
            stringJoiner.add(eachLine);
        }
        return stringJoiner.toString();
    }


    @Override
    public AlertTemplateVisualizationRespVO getAlertTemplateVisualizationDetail(String alertTemplateBody) {
        String step1Result = alertTemplateBody.replaceAll(">\\*\\*", "").replaceAll("\\*", "");
        String[] alertLineBody = step1Result.split("\\n");
        List<AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem> alertTemplatePropertiesItems = new ArrayList<>();

        for (String alertLine : alertLineBody) {
            String[] alertContent = alertLine.split(EACH_LINE_TEMPLATE_SPLIT);
            AssertUtils.isTrue(alertContent.length >= KEY_VALUE_LENGTH,"告警模版解析异常");

            //解析模版里面的key，value部分内容
            String key = alertContent[0].trim();
            String value = alertLine
                    .replaceAll(key,StringUtils.EMPTY)
                    .replaceAll(EACH_LINE_TEMPLATE_SPLIT,StringUtils.EMPTY)
                    .trim();

            //告警内容拆解成文本 + 颜色组合
            alertTemplatePropertiesItems.add(this.parseColorAndContent(key,value));
        }

        return AlertTemplateVisualizationRespVO.builder()
                .variables(alertTemplatePropertiesItems)
                .colors(JsonUtils.toList(apolloApplicationConfig.getAlertTemplateColors(), SelectionItemVO.class))
                .build();
    }

    /**
     * 解析告警模版颜色和内容
     *
     * @param key
     * @param value
     * @return
     */
    private AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem parseColorAndContent(String key, String value) {
        Pattern pattern = Pattern.compile(FONT_COLOR_PATTERN);
        AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem item = new AlertTemplateVisualizationRespVO.AlertTemplatePropertiesItem();
        item.setKey(key);
        String color = extractColor(pattern, value);
        if (color != null) {
            value = value.replaceAll(FONT_BODY_PATTERN, "$1");
            item.setColor(color);
        } else {
            //没有颜色部分，默认黑色
            item.setColor(BLACK_COLOR);
        }
        item.setSelectionItemVO(new SelectionItemVO(value, value));
        return item;
    }

    /**
     * 截取字段颜色
     *
     * @param pattern
     * @param text
     * @return
     */
    private String extractColor(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return null;
    }

    /**
     * 生成模版内容，限制模版长度
     *
     * @param contentMap
     */
    private String generateNotifyBody(Map<String, Object> contentMap, AlertTemplatePO alertTemplatePO) {
        try {
            String preVariableRule;
            // 添加脚本前置变量配置
            if(AlertTemplateEditTypeEnum.VISUALIZATION.getCode().equals(alertTemplatePO.getEditType())) {
                preVariableRule = apolloApplicationConfig.getNotifyTemplatePreVariableRule() + "**" + alertTemplatePO.getTemplateName() + "** \n";
            } else {
                preVariableRule = apolloApplicationConfig.getNotifyTemplatePreVariableRule() + "\n";
            }
            String transformRule = preVariableRule + alertTemplatePO.getTransformRule() + "\n" + apolloApplicationConfig.getNotifyTemplateEndVariableRule();
            return this.generateNotifyBodyNotOversize(contentMap, transformRule);
        } catch (Exception e) {
            log.error("transformInput error:{} ,templateId is {},contentMap:{}", e, alertTemplatePO.getId(), contentMap);
            throw new BusinessException("template transform error");
        }
    }

    /**
     * 核对消息体是否超过阈值
     *
     * @param contentMap
     * @param transformRule
     * @throws TransformException
     */
    private String generateNotifyBodyNotOversize(Map<String, Object> contentMap, String transformRule) throws TransformException {
        String transformerBody = String.valueOf(DataTransformer.evaluate(JsonUtils.toString(contentMap), transformRule, new HashMap<>())).trim();
        int lenDiff = apolloApplicationConfig.getTemplateMaxLen() - transformerBody.length();
        if (lenDiff >= 0) {
            return transformerBody;
        }
        lenDiff = Math.abs(lenDiff);
        //目前线上超出限制场景 是因为描述字段过长
        String desc = contentMap.getOrDefault("description", StringUtils.EMPTY).toString();
        if (desc.length() > lenDiff) {
            desc = desc.substring(0, desc.length() - (lenDiff + 3)) + OMIT_SIGNAL;
            contentMap.put("description", desc);
            log.info("description field oversize, lenDiff is {}",lenDiff);
            return String.valueOf(DataTransformer.evaluate(JsonUtils.toString(contentMap), transformRule, new HashMap<>())).trim();
        }
        log.warn("could not simply desc field,lenDiff is:{},contentMap:{}", lenDiff, contentMap);
        //兜底策略:直接模版截断
        return transformerBody.substring(0, (transformerBody.length() - lenDiff)) + OMIT_SIGNAL;
    }

    /**
     * 获取模版使用次数
     *
     * @param templateId
     * @return
     */
    private String getTemplateUseCount(Long templateId) {
        try {
            SimpleDateFormat df = new SimpleDateFormat("yyyyMMdd");
            String dayStr = df.format(new Date());
            RAtomicLong useTime = redisson.getAtomicLong(CacheKey.TEMPLATE_USE_TIME.format(String.valueOf(templateId), dayStr));
            return String.format(USE_TIME_PER_DAY,useTime.get());
        } catch (Exception e) {
            log.error("error is :", e);
        }
        return null;
    }

    /**
     * 删除模版缓存
     *
     * @param id
     * @return
     */
    private boolean deleteTemplateCache(long id) {
        RBucket<AlertTemplatePO> templatePORBucket = redisson.getBucket(CacheKey.TEMPLATE_INFO_CACHE.format(String.valueOf(id)), JsonJacksonCodec.INSTANCE);
        templatePORBucket.delete();
        return true;
    }


}
