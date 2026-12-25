package io.omnitracing.alerthub.handler;

import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.repository.domain.HubDutyScheduleRulePO;
import io.omnitracing.alerthub.service.DutyScheduleRuleService;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleRuleReq;
import io.omnitracing.alerthub.util.DateUtil;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Set;

/**
 * @create 2024/9/5 16:35
 */
@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class DutyScheduleRuleServiceTest {

    @Autowired
    private DutyScheduleRuleService dutyScheduleRuleService;

    @Test
    public void testAdd() {
        for (int i = 0; i < 10; i++) {
            DutyScheduleRuleAddReq req = new DutyScheduleRuleAddReq();
            req.setName("test");
            Date date = new Date();
            req.setStartTime(DateUtil.addDay(date, -1));
            req.setEndTime(DateUtil.addDay(date, 1));
            ArrayList<Long> userIds = new ArrayList<>();
            userIds.add(1L);
            userIds.add(2L);
            req.setUserIds(userIds);
            req.setGroupId(1L);
            req.setScheduleId(1L);
            HubDutyScheduleRulePO insert = dutyScheduleRuleService.insert(req);
            System.out.println(insert);
            DutyScheduleRuleAddReq update = new DutyScheduleRuleAddReq();
            update.setId(insert.getId());
            update.setName("test2");
            update.setStartTime(DateUtil.addDay(new Date(), -3));
            dutyScheduleRuleService.update(update);
        }
//        dutyScheduleService.delete(update.getId());

//
//        List<HubDutySchedulePO> hubDutySchedulePOS = dutyScheduleService.queryByTime(DateUtil.addDay(new Date(), -10), DateUtil.addDay(new Date(), 10));
//        for (HubDutySchedulePO hubDutySchedulePO : hubDutySchedulePOS) {
//            System.out.println(JsonUtils.toString(hubDutySchedulePO.model2vo()));
//        }
    }


    @Test
    public void testUpdate() {
        DutyScheduleRuleAddReq req = new DutyScheduleRuleAddReq();
        req.setName("test");
        req.setStartTime(DateUtil.addDay(new Date(), -1));
        req.setEndTime(DateUtil.addDay(new Date(), 1));
        ArrayList<Long> userIds = new ArrayList<>();
        userIds.add(1L);
        userIds.add(2L);
        req.setUserIds(userIds);
        req.setGroupId(1L);
        req.setScheduleId(1L);
        HubDutyScheduleRulePO insert = dutyScheduleRuleService.insert(req);
        System.out.println(insert);
        DutyScheduleRuleAddReq update = new DutyScheduleRuleAddReq();
        update.setId(insert.getId());
        update.setName("test2");
        update.setStartTime(DateUtil.addDay(new Date(), -3));
        dutyScheduleRuleService.update(update);

//
//        List<HubDutySchedulePO> hubDutySchedulePOS = dutyScheduleService.queryByTime(DateUtil.addDay(new Date(), -10), DateUtil.addDay(new Date(), 10));
//        hubDutySchedulePOS.forEach(System.out::println);
    }


    @Test
    public void testList() {
        Set<Long> longs = dutyScheduleRuleService.queryOnDutyStaff(Arrays.asList(1L, 2L, 3L, 4L, 5L));
        System.out.println(longs);
        dutyScheduleRuleService.query(new DutyScheduleRuleReq());
    }
}
