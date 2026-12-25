package io.omnitracing.alerthub.util;

import com.baomidou.mybatisplus.core.toolkit.CollectionUtils;
import com.baomidou.mybatisplus.core.toolkit.StringUtils;
import io.omnitracing.alerthub.util.transform.DataTransformer;
import io.omnitracing.alerthub.util.transform.TransformException;
import io.omnitracing.alerthub.common.constants.AlertDispatcherConstants;
import io.omnitracing.alerthub.common.enums.AlertStrategyOperatorEnum;
import io.omnitracing.alerthub.common.enums.AlertStrategyScriptEnum;
import io.omnitracing.alerthub.web.controller.req.AlertDispatcherRuleItemVO;
import io.omnitracing.alerthub.web.controller.req.DayOfWeekEditItemVO;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Set;


/**
 * @create 2024/1/3 11:32
 * @description 告警分派的脚本处理工具
 */
@Slf4j
public class AlertDispatchScriptUtils {


    private static String BEGIN = "#set($elem = $exchange.jsonpath('$'))\n";
    private static String IF_BLOCK = "#if(%s && %s)true #stop #end\n";
    private static String DEFAULT_TRUE = " true ";
    private static String MATCHES_BLOCK = "$!String.matches($!elem.%s,'%s')";
    private static String IF_RULE_CONDITION_BLOCK = "$!elem.%s%s%s";
    private static String IF_TIME_CONDITION_BLOCK = "$!elem.extTriggerDayOfWeek==%s && $!elem.extTriggerTimeOfDay>%s && $!elem.extTriggerTimeOfDay<%s";

    /**
     * 生成分派脚本逻辑
     *
     * @param dayOfWeekEditItemVOS
     * @return
     */
    public static String buildDispatchScript(List<DayOfWeekEditItemVO> dayOfWeekEditItemVOS, List<List<AlertDispatcherRuleItemVO>> alertDispatcherRuleItemVOS) {
        StringBuffer stb = new StringBuffer();
        stb.append(BEGIN);
        if (CollectionUtils.isEmpty(dayOfWeekEditItemVOS) && CollectionUtils.isEmpty(alertDispatcherRuleItemVOS)) {
            stb.append(DEFAULT_TRUE);
        } else if (CollectionUtils.isEmpty(dayOfWeekEditItemVOS)) {
            String ruleStr = buildRuleIfBlock(alertDispatcherRuleItemVOS);
            stb.append(String.format(IF_BLOCK, "true", ruleStr));
        } else {
            for (DayOfWeekEditItemVO dayOfWeekEditItemVO : dayOfWeekEditItemVOS) {
                String dayOfWeekStr;
                for (Integer dayOfWeek : dayOfWeekEditItemVO.getDayOfWeek()) {
                    AssertUtils.isTrue(StringUtils.isNotBlank(dayOfWeekEditItemVO.getBeginTime()) && StringUtils.isNotBlank(dayOfWeekEditItemVO.getEndTime()), "日期条件格式异常");
                    dayOfWeekStr = String.format(IF_TIME_CONDITION_BLOCK, dayOfWeek, dayOfWeekEditItemVO.getBeginTime().replaceAll(":", ""), dayOfWeekEditItemVO.getEndTime().replaceAll(":", ""));
                    StringBuffer ruleStb = new StringBuffer("( ");
                    if (CollectionUtils.isEmpty(alertDispatcherRuleItemVOS)) {
                        ruleStb.append(" true ");
                    } else {
                        String ruleIfBlock = buildRuleIfBlock(alertDispatcherRuleItemVOS);
                        ruleStb.append(ruleIfBlock);
                    }
                    ruleStb.append(" ) ");
                    stb.append(String.format(IF_BLOCK, dayOfWeekStr, ruleStb));
                }
            }
        }
        return stb.toString();
    }

    /**
     * 构建规则部分的if语句模块
     *
     * @param alertDispatcherRuleItemVOS
     * @return
     */
    private static String buildRuleIfBlock(List<List<AlertDispatcherRuleItemVO>> alertDispatcherRuleItemVOS) {
        StringBuffer ruleStb = new StringBuffer();
        int total = alertDispatcherRuleItemVOS.size();
        for (int i = 0; i < total; i++) {
            List<AlertDispatcherRuleItemVO> alertDispatcherRuleItemVO = alertDispatcherRuleItemVOS.get(i);
            if (CollectionUtils.isEmpty(alertDispatcherRuleItemVO)) {
                continue;
            }
            StringBuffer ifMultiContent = new StringBuffer("(");
            int size = alertDispatcherRuleItemVO.size();
            for (int j = 0; j < size; j++) {
                AlertDispatcherRuleItemVO itemVO = alertDispatcherRuleItemVO.get(j);
                AlertStrategyOperatorEnum operator = AlertStrategyOperatorEnum.getCode(itemVO.getOperate());
                if (operator == null) {
                    throw new IllegalArgumentException("Invalid operate value: " + itemVO.getOperate());
                }
                String[] matchValArr = itemVO.getValue();
                StringBuffer orMultiContent = new StringBuffer("(");
                int p = 0;
                for (String matchVal : matchValArr) {
                    orMultiContent.append(buildPatternMatchOrExactBlock(itemVO.getKey(), itemVO.getOperate(), matchVal));
                    if (p != matchValArr.length - 1) {
                        //示例：$!elem.groupId=='test-group'，key:groupId,operate:==,matchVal:test-group
                        if (AlertStrategyOperatorEnum.EQUAL.equals(operator)) {
                            orMultiContent.append(AlertStrategyScriptEnum.OR.getCode());
                        } else {
                            orMultiContent.append(AlertStrategyScriptEnum.AND.getCode());
                        }
                    } else {
                        orMultiContent.append(" ) ");
                    }
                    p++;
                }
                ifMultiContent.append(orMultiContent);
                if (size > 1 && j < size - 1) {
                    ifMultiContent.append(AlertStrategyScriptEnum.AND.getCode());
                } else {
                    ifMultiContent.append(" ) ");
                }
            }
            if (i < total - 1) {
                ifMultiContent.append(AlertStrategyScriptEnum.OR.getCode());
            }
            ruleStb.append(ifMultiContent);
        }
        return ruleStb.toString();
    }

    // Copy 的到处都是..... !!!!!
    public static String buildReceiverStr(List<String> receiverNameList) {
        StringBuffer stb = new StringBuffer();
        for (String receiverName : receiverNameList) {
            stb.append(String.format(AlertDispatcherConstants.RECEIVER_FORMAT_STR, receiverName));
        }
        return stb.toString();
    }

    /**
     * 构建精确匹配，通配符，正则表达式语句块
     *
     * @param input
     * @param operate
     * @param key
     * @return
     */
    private static String buildPatternMatchOrExactBlock(String key, String operate, String input) {
        //精确匹配，通配符，正则表达式匹配
        if (input.startsWith("/") && input.endsWith("/")) {
            String regex = input.substring(1, input.length() - 1);
            return String.format(MATCHES_BLOCK, key, regex);
        } else if (input.contains("*")) {
            String regex = input.replace("*", ".*");
            return String.format(MATCHES_BLOCK, key, regex);
        }
        return String.format(IF_RULE_CONDITION_BLOCK, key, operate, "'" + input + "'");
    }

    private static String convertInputResult(String input, String key) {
        String result;
        try {
            Integer.valueOf(input);
            result = input;
        } catch (NumberFormatException e) {
            //精确匹配，通配符，正则表达式匹配
            if (input.startsWith("/") && input.endsWith("/")) {
                String regex = input.substring(1, input.length() - 1);
                result = String.format(MATCHES_BLOCK, key, regex);
            } else if (input.contains("*")) {
                String regex = input.replace("*", ".*");
                result = String.format(MATCHES_BLOCK, key, regex);
            } else {
                result = "'" + input + "'";
            }
        }
        return result;
    }


    public static boolean match(String scriptContent, String input) {
        String result = null;
        try {
            if (StringUtils.isBlank(scriptContent)) {
                return true;
            }
            result = String.valueOf(DataTransformer.evaluate(input, scriptContent, new HashMap<>()));
            if (StringUtils.isBlank(result)) {
                return false;
            }
            return Boolean.valueOf(result.trim());
        } catch (TransformException e) {
            log.error("error is ", e);
            return false;
        }
    }

}
