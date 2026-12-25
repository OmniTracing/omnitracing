package io.omnitracing.alerthub.service;

import io.omnitracing.alerthub.common.bo.req.AlertBodyGenerateReqBO;
import io.omnitracing.alerthub.model.BasePageData;
import io.omnitracing.alerthub.repository.domain.AlertTemplatePO;
import io.omnitracing.alerthub.web.controller.req.AlertTemplateReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateEditReqVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateVisualizationRespVO;
import io.omnitracing.alerthub.web.controller.resp.AlertTemplateRespVO;
import io.omnitracing.alerthub.web.controller.resp.SelectionItemVO;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * @create 2023/12/27 12:42
 * @description 告警模版service
 */
public interface AlertTemplateService {


    /**
     * 根据主键id查询告警模版
     *
     * @param id
     * @return
     */
    AlertTemplatePO queryByTemplateId(Long id);

    /**
     * 批量搜索模版
     *
     * @param projectId
     * @return
     */
    List<AlertTemplatePO> queryByProjectId(Integer projectId);

    /**
     * 添加告警模版
     *
     * @param alterTemplatePO
     * @return
     */
    Long addOne(AlertTemplatePO alterTemplatePO);

    /**
     * 按照主键id更新告警模版
     *
     * @param alertTemplatePO
     * @return
     */
    boolean updateOneById(AlertTemplatePO alertTemplatePO);


    /**
     * 记录模版的使用次数
     * @param templateId
     */
    void incrTemplateUseTime(Long templateId);

    /**
     * 查询详情
     *
     * @param alertTemplateReqVO
     * @return
     */
    AlertTemplateRespVO detail(AlertTemplateReqVO alertTemplateReqVO);

    /**
     * 模版列表
     *
     * @param alertTemplateReqVO
     * @return
     */
    BasePageData<AlertTemplateRespVO> list(AlertTemplateReqVO alertTemplateReqVO);

    /**
     * 移除告警模版
     *
     * @param id
     * @return
     */
    boolean removeOneById(long id);

    /**
     * 根据已有模版内容生成转换结果
     *
     * @param alertBodyGenerateReqBO
     * @return
     */
    String buildTransformResult(AlertBodyGenerateReqBO alertBodyGenerateReqBO);

    /**
     * 根据自定义规则内容生成转换结果
     *
     * @param alertTemplateReqVO
     * @return
     */
    String buildTransformResultByRule(AlertTemplateReqVO alertTemplateReqVO);

    /**
     * 模拟通知
     *
     * @param alertTemplateReqVO
     * @return
     */
    boolean mockNotify(AlertTemplateReqVO alertTemplateReqVO);

    /**
     * 展示标签key集合
     *
     * @return
     */
    List<SelectionItemVO> listVariables();

    /**
     * 获取模版变量配置
     *
     * @return
     */
    AlertTemplateVisualizationRespVO getTemplateProperties();

    /**
     * 将模版结构的内容变为可视化字符串
     *
     * @param editReqVO
     * @return
     */
    String convertToTemplateBody(AlertTemplateEditReqVO editReqVO);

    /**
     * 将告警脚本转换为标准化结构返回前端
     *
     * @param alertTemplateBody
     * @return
     */
    AlertTemplateVisualizationRespVO getAlertTemplateVisualizationDetail(String alertTemplateBody);


}
