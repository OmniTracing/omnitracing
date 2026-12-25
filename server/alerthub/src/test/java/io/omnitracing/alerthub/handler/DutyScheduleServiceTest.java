package io.omnitracing.alerthub.handler;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.Bootstrap;
import io.omnitracing.alerthub.common.enums.ConfigStatusEnum;
import io.omnitracing.alerthub.repository.domain.HubDutySchedulePO;
import io.omnitracing.alerthub.service.DutyScheduleService;
import io.omnitracing.alerthub.util.JsonUtils;
import io.omnitracing.alerthub.web.controller.req.DutyScheduleAddReq;
import io.omnitracing.alerthub.web.controller.req.DutySchedulePageReq;
import io.omnitracing.alerthub.web.controller.resp.HubDutyScheduleVO;
import org.junit.FixMethodOrder;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringJUnit4ClassRunner;

import java.util.Arrays;
import java.util.List;

/**
 * @create 2024/9/9 16:33
 */
@FixMethodOrder
@RunWith(SpringJUnit4ClassRunner.class)
@SpringBootTest(classes = Bootstrap.class, webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
public class DutyScheduleServiceTest {

    @Autowired
    private DutyScheduleService dutyScheduleService;

    @Test
    public void test() {
        DutyScheduleAddReq req = new DutyScheduleAddReq();
        req.setName("测试值班");
        req.setGroupId(1L);
        HubDutySchedulePO po = dutyScheduleService.insert(req);

        List<HubDutySchedulePO> list = dutyScheduleService.listEnabled(Arrays.asList(po.getId()));
        for (HubDutySchedulePO hubDutySchedulePO : list) {
            System.out.println("listEnabled----" + JsonUtils.toString(hubDutySchedulePO));
        }

        DutyScheduleAddReq update = new DutyScheduleAddReq();
        update.setName(po.getName() + "_" + "更新");
        update.setId(po.getId());
        update.setStatus(ConfigStatusEnum.DISABLED.getCode());
        dutyScheduleService.update(update);

        DutySchedulePageReq pageReq = new DutySchedulePageReq();
        Page<HubDutyScheduleVO> page = dutyScheduleService.page(pageReq);
        page.getRecords().forEach(o -> System.out.println("page---" + JsonUtils.toString(o)));

        dutyScheduleService.delete(po.getId());
        page = dutyScheduleService.page(pageReq);
        page.getRecords().forEach(o -> System.out.println("delete page---" + JsonUtils.toString(o)));
    }
}
