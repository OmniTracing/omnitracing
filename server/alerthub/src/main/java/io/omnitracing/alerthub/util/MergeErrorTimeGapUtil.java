package io.omnitracing.alerthub.util;

import io.omnitracing.alerthub.common.bo.resp.ErrorTimeGapRespBO;
import lombok.AllArgsConstructor;
import lombok.Data;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * @create 2024/2/29 11:46
 * @description 将所有故障的开始时间，结束时间都放入一起，然后聚合得出最终的故障时间段，用于做统计使用。场景和leeCode经典题目相似：https://leetcode.cn/problems/merge-intervals/description/
 */
public class MergeErrorTimeGapUtil {

    public List<ErrorTimeGapRespBO> errorTimeGapRespBOList = new ArrayList<>();

    public List<ErrorTimeGapRespBO> getErrorTimeGapRespBOList() {
        return errorTimeGapRespBOList;
    }

    public void push(ErrorTimeGapRespBO errorTimeGapRespBO) {
        if (CollectionUtils.isEmpty(errorTimeGapRespBOList)) {
            errorTimeGapRespBOList.add(errorTimeGapRespBO);
        } else {
            int size = errorTimeGapRespBOList.size();
            ErrorTimeGapRespBO lastPushOne = errorTimeGapRespBOList.get(size - 1);
            MergeResult mergeResult = mergeErrorTimeGap(lastPushOne, errorTimeGapRespBO);
            if (mergeResult.isCanMerge()) {
                errorTimeGapRespBOList.remove(size - 1);
                errorTimeGapRespBOList.add(mergeResult.getMergeResult());
            } else {
                errorTimeGapRespBOList.add(mergeResult.getMergeResult());
            }
        }
    }

    public long count() {
        long totalErrorTime = 0;
        for (ErrorTimeGapRespBO errorTimeGapRespBO : errorTimeGapRespBOList) {
            totalErrorTime = totalErrorTime + (errorTimeGapRespBO.getCloseTime() - errorTimeGapRespBO.getStartTime());
        }
        return totalErrorTime;
    }

    //所有时间重叠的故障先进行一轮合并
    //next的startTime一定是大于current的startTime
    private MergeResult mergeErrorTimeGap(ErrorTimeGapRespBO current, ErrorTimeGapRespBO next) {
        long begin = current.getStartTime();
        long end = current.getCloseTime();
        ErrorTimeGapRespBO mergeResult = new ErrorTimeGapRespBO();
        if (current.getCloseTime() > next.getCloseTime()) {
            //不变
            mergeResult.setStartTime(begin);
            mergeResult.setCloseTime(end);
            return new MergeResult(true, mergeResult);
        } else {
            //有重叠时间段
            if (current.getCloseTime() >= next.getStartTime()) {
                end = next.getCloseTime();
                mergeResult.setStartTime(begin);
                mergeResult.setCloseTime(end);
                return new MergeResult(true, mergeResult);
            } else {
                mergeResult.setStartTime(begin);
                mergeResult.setCloseTime(end);
                return new MergeResult(false, next);
            }
        }
    }

    @AllArgsConstructor
    @Data
    class MergeResult {
        boolean canMerge;
        ErrorTimeGapRespBO mergeResult;
    }
}
