package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.HubDutyScheduleRulePO;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleRuleVO;

import java.util.List;
import java.util.Set;

/**
 * 值班相关操作
* @description 针对表【hub_duty_schedule_rule(值班规则表)】的数据库操作Service
* @createDate 2024-09-05 14:53:34
*/
public interface DutyScheduleRuleService extends IService<HubDutyScheduleRulePO> {

    /**
     * 新增
     *
     * @param req
     */
    HubDutyScheduleRulePO insert(DutyScheduleRuleAddReq req);


    /**
     * 更新
     *
     * @param req
     */
    HubDutyScheduleRulePO update(DutyScheduleRuleAddReq req);

    /**
     * 删除
     * @param id
     */
    void delete(Long id);

    /**
     * 通过ID查询正在值班的人员
     *
     * @param scheduleIds 值班ID列表
     * @return
     */
    Set<Long> queryOnDutyStaff(List<Long> scheduleIds);

    /**
     * 前端查询
     * @param req
     * @return
     */
    List<HubDutyScheduleRuleVO> query(DutyScheduleRuleReq req);



}
