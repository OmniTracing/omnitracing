package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.dto.ChatFeedbackRequestDTO;
import io.omnitracing.observation.ai.service.ChatFeedbackService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.vo.ChatFeedbackVO;
import io.omnitracing.observation.ai.vo.req.ChatFeedbackRequestVO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 对话反馈控制器
 * 提供用户对 Agent 对话回答的点赞/点踩反馈提交与查询接口
 *
 * @date 2026/7/9
 */
@Slf4j
@RestController
@RequestMapping("/chat/feedback")
public class ChatFeedbackController {

    @Resource
    private ChatFeedbackService chatFeedbackService;

    /**
     * 提交反馈（upsert 语义：同一用户对同一消息仅保留一条记录，以最新为准）
     *
     * @param vo 反馈请求 VO
     * @return 反馈统计 VO（含点赞/点踩计数 + 当前用户反馈状态）
     */
    @PostMapping
    public BaseResponse<ChatFeedbackVO> submit(@RequestBody ChatFeedbackRequestVO vo) {
        AssertUtils.notNull(vo, "请求体不能为空");
        AssertUtils.notBlank(vo.getMessageId(), "messageId不能为空");
        AssertUtils.notNull(vo.getSessionId(), "sessionId不能为空");
        AssertUtils.notBlank(vo.getFeedbackType(), "feedbackType不能为空");
        AssertUtils.notBlank(vo.getFeedbackUser(), "feedbackUser不能为空");

        log.info("提交对话反馈, messageId={}, sessionId={}, feedbackType={}, feedbackUser={}",
                vo.getMessageId(), vo.getSessionId(), vo.getFeedbackType(), vo.getFeedbackUser());

        ChatFeedbackRequestDTO dto = new ChatFeedbackRequestDTO();
        BeanUtils.copyProperties(vo, dto);
        chatFeedbackService.submitFeedback(dto);

        // 返回最新统计
        ChatFeedbackVO result = chatFeedbackService.getFeedbackByMessageId(vo.getMessageId(), vo.getFeedbackUser());
        return BaseResponse.build(result);
    }

    /**
     * 查询单条消息的反馈统计
     *
     * @param messageId     消息唯一 ID
     * @param feedbackUser  当前反馈用户标识（用于查当前用户反馈状态，可空）
     * @return 反馈统计 VO
     */
    @GetMapping("/{messageId}")
    public BaseResponse<ChatFeedbackVO> get(@PathVariable String messageId,
                                             @RequestParam(required = false) String feedbackUser) {
        AssertUtils.notBlank(messageId, "messageId不能为空");

        ChatFeedbackVO result = chatFeedbackService.getFeedbackByMessageId(messageId, feedbackUser);
        return BaseResponse.build(result);
    }
}
