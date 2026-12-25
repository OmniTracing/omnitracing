package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.web.controller.req.LabelKeysQuery;
import io.omnitracing.alerthub.web.controller.req.LabelValueQuery;
import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;

import java.util.List;

/**
 * @create 2024/1/25 17:07
 * @description
 */
public interface HelpService {


    /**
     * 下拉筛选key查询
     *
     * @return
     */
    List<SelectionItemVO> labelKeys();

    /**
     * 下拉筛选value查询
     * @param query
     * @return
     */
    List<SelectionItemVO> labelValues(LabelValueQuery query);
}
