package io.omnitracing.alerthub.web.controller.resp;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * @create 2024/1/3 20:47
 * @description
 */
@Data
public class AlertStrategyBaseConfigInfoVO {

    private List<SelectionItemVO> userList = new ArrayList<>();

    private List<SelectionItemVO> templateList = new ArrayList<>();

    private List<SelectionItemVO> userGroupList = new ArrayList<>();

    private List<SelectionItemVO> singleChannelList = new ArrayList<>();

    private List<SelectionItemVO> groupChannelList = new ArrayList<>();

    private List<SelectionItemVO> operateList = new ArrayList<>();

    /**
     * 值班信息
     */
    private List<SelectionItemVO> dutyScheduleList = new ArrayList<>();
}
