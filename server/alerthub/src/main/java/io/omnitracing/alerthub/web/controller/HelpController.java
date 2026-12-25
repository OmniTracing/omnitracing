package io.omnitracing.alerthub.web.controller;

import io.omnitracing.alerthub.model.BaseResponse;
import io.omnitracing.alerthub.service.HelpService;
import io.omnitracing.alerthub.web.controller.req.LabelKeysQuery;
import io.omnitracing.alerthub.web.controller.req.LabelValueQuery;
import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/help")
public class HelpController {

    @Autowired
    private HelpService helpService;

    /**
     * {
     *     "request_id": "afb406cbe5fa1daabfb5853149252c9b",
     *     "data": [
     *         {
     *             "value": "labels.cate",
     *             "label": "cate"
     *         },
     *         {
     *             "value": "labels.check",
     *             "label": "check"
     *         },
     *         {
     *             "value": "labels.cluster",
     *             "label": "cluster"
     *         },
     *         {
     *             "value": "labels.datasource_id",
     *             "label": "datasource_id"
     *         },
     *         {
     *             "value": "labels.group_id",
     *             "label": "group_id"
     *         },
     *         {
     *             "value": "labels.group_name",
     *             "label": "group_name"
     *         },
     *         {
     *             "value": "labels.interface",
     *             "label": "interface"
     *         },
     *         {
     *             "value": "labels.method",
     *             "label": "method"
     *         },
     *         {
     *             "value": "labels.prom_eval_interval",
     *             "label": "prom_eval_interval"
     *         },
     *         {
     *             "value": "labels.prom_ql",
     *             "label": "prom_ql"
     *         },
     *         {
     *             "value": "labels.rule_id",
     *             "label": "rule_id"
     *         },
     *         {
     *             "value": "labels.rule_note",
     *             "label": "rule_note"
     *         },
     *         {
     *             "value": "labels.rule_prod",
     *             "label": "rule_prod"
     *         },
     *         {
     *             "value": "labels.source",
     *             "label": "source"
     *         },
     *         {
     *             "value": "labels.trigger_value",
     *             "label": "trigger_value"
     *         },
     *         {
     *             "value": "labels.仪表盘链接",
     *             "label": "仪表盘链接"
     *         }
     *     ]
     * }
     * @return
     */

    @GetMapping("/label_keys")
    public BaseResponse<List<SelectionItemVO>> labelKeys() {
        // 查询历史故障的 label-keys, 走 ES 聚合查询 labels
        return BaseResponse.build(helpService.labelKeys());
    }

    /**
     * end_time:1706095571
     * label_key: "labels.rule_id"
     * start_time:1706009171
     */
    @GetMapping("/label_values")
    public BaseResponse<List<SelectionItemVO>> labelValues(LabelValueQuery query) {
        return BaseResponse.build(helpService.labelValues(query));
    }


}
