package io.omnitracing.alerthub.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import io.omnitracing.alerthub.repository.domain.HubDutySchedulePO;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutySchedulePageReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleVO;

import java.util.List;

/**
 * @description 针对表【hub_duty_schedule(值班表)】的数据库操作Service
 * @createDate 2024-09-09 10:36:13
 */
public interface DutyScheduleService extends IService<HubDutySchedulePO> {

    /**
     * 新增
     *
     * @param req
     */
    HubDutySchedulePO insert(DutyScheduleAddReq req);


    /**
     * 更新
     *
     * @param req
     */
    HubDutySchedulePO update(DutyScheduleAddReq req);

    /**
     * 删除
     *
     * @param id
     */
    void delete(Long id);

    /**
     * 通过ID查询启用的值班
     *
     * @param ids
     * @return
     */
    List<HubDutySchedulePO> listEnabled(List<Long> ids);

    /**
     * 查询最近一百条值班信息
     *
     * @param groupId
     * @return
     */
    List<HubDutySchedulePO> listLastSchedule(Long groupId);

    /**
     * 分页查询
     *
     * @param req
     * @return
     */
    Page<HubDutyScheduleVO> page(DutySchedulePageReq req);
}
