package io.omnitracing.alerthub.web.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.omnitracing.alerthub.exception.BizException;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.model.BasePageResponse;
import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.impl.AlertService;
import io.omnitracing.alerthub.web.controller.req.AlertReq;
import io.omnitracing.alerthub.web.controller.resp.AlertInfoVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 告警列表
 * @create 2024/1/18 20:20
 */
@RestController
@RequestMapping("/alert")
public class AlertController {

    @Autowired
    private AlertService alertService;

    /**
     * 获取告警信息
     *
     * @param alertId
     * @return
     */
    @GetMapping("/info/{alertId}")
    public BaseResponse<AlertInfoVO> info(@PathVariable String alertId) throws BizException {
        AlertInfoVO alertInfoVO = alertService.getInfoByAlertId(alertId);
        return new BaseResponse<>(alertInfoVO);
    }


    /**
     * 获取告警列表
     * @param req
     * @return
     */
    @GetMapping("/list")
    public BasePageResponse<AlertInfoVO> list(AlertReq req) throws BizException {
        Page<AlertInfoVO> page = alertService.listByPage(req);
        if (page == null) {
            return new BasePageResponse<>(new BasePageData<>(false, null, 0L));
        }
        return new BasePageResponse<>(new BasePageData<>(page.hasNext()  , page.getRecords(), page.getTotal()));
    }
}
