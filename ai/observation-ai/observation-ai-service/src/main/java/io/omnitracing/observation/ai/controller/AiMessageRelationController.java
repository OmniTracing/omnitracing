package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.dto.chat.SessionPageDTO;
import io.omnitracing.observation.ai.entity.AiMessageRelation;
import io.omnitracing.observation.ai.service.AiMessageRelationService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.utils.LoginUtils;
import io.omnitracing.observation.ai.vo.SessionVO;
import io.omnitracing.observation.ai.vo.req.CreateRelationRequestVO;
import io.omnitracing.observation.ai.vo.req.DeleteRelationReqVO;
import io.omnitracing.observation.ai.vo.req.UpdateChatRelationReqVO;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * AI消息关联（会话）接口
 * 会话由 Kafka 告警自动创建，前端仅查询
 *
 * @date 2026/6/30
 */
@RestController
@RequestMapping("/measure/relation")
public class AiMessageRelationController {

    @Resource
    private AiMessageRelationService aiMessageRelationService;

    /**
     * 游标分页查询指定创建人的会话列表
     *
     * @param cursor   游标（id，传 0 表示从头拉取）
     * @param size     每页条数（默认 20）
     * @return 游标分页结果（list / nextCursor / hasMore）
     */
    @GetMapping("/page")
    public BaseResponse<SessionPageDTO> page(
            @RequestParam(defaultValue = "0") Long cursor,
            @RequestParam(defaultValue = "20") Integer size) {
        SessionPageDTO result = aiMessageRelationService.getSession(LoginUtils.getStaffName(), cursor, size);
        return BaseResponse.build(result);
    }

    /**
     * 游标分页查询指定创建人的会话列表
     *
     * @param request
     * @return 对话关联记录对象
     */
    @PostMapping("/create")
    public BaseResponse<SessionVO> create(@RequestBody CreateRelationRequestVO request) {
        String title = StringUtils.defaultIfBlank(request.getTitle(), "未命名会话");
        AiMessageRelation aiMessageRelation = aiMessageRelationService.createRelation(title, LoginUtils.getStaffName());
        // PO → VO
        SessionVO vo = new SessionVO();
        BeanUtils.copyProperties(aiMessageRelation, vo);
        return BaseResponse.build(vo);
    }

    /**
     * 更新会话标题
     *
     * @param updateChatRelationReqVO 更新对话关联关系VO
     * @return 更新后的会话对象
     */
    @PostMapping("/updateTitle")
    public BaseResponse<Boolean> updateTitle(@RequestBody UpdateChatRelationReqVO updateChatRelationReqVO) {
        AssertUtils.notNull(updateChatRelationReqVO.getSessionId(), "sessionId不能为空");
        AssertUtils.notNull(updateChatRelationReqVO.getTitle(), "title不能为空");
        boolean updateStatus = aiMessageRelationService.updateTitle(updateChatRelationReqVO.getSessionId(), updateChatRelationReqVO.getTitle(),
                LoginUtils.getStaffName());
        return BaseResponse.build(updateStatus);
    }

    /**
     * 删除指定会话（逻辑删除）
     *
     * @param deleteRelationReqVO 删除请求（含 sessionId）
     * @return 操作结果
     */
    @PostMapping("/delete")
    public BaseResponse<Void> delete(@RequestBody DeleteRelationReqVO deleteRelationReqVO) {
        AssertUtils.notNull(deleteRelationReqVO.getSessionId(), "sessionId不能为空");
        aiMessageRelationService.deleteBySessionId(deleteRelationReqVO.getSessionId());
        return BaseResponse.build();
    }

}