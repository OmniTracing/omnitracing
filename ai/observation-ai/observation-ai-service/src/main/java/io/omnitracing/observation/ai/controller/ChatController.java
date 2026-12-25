package io.omnitracing.observation.ai.controller;

import io.omnitracing.observation.ai.service.impl.ChatAsyncService;
import io.omnitracing.observation.ai.utils.AssertUtils;
import io.omnitracing.observation.ai.utils.LoginUtils;
import io.omnitracing.observation.ai.vo.req.ChatRequestVO;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;

/**
 * 对话控制器
 * 负责前端用户与智能体的对话交互：
 * ① 建立SSE长连接，供智能体回复流式推送给前端
 * ② 接收用户提问，存储消息并异步调用智能体
 *
 * @date 2026/6/30
 */
@RestController
@RequestMapping("/chat")
public class ChatController {

    @Resource
    private ChatAsyncService chatAsyncService;

    /**
     * 用户提问
     * 保存用户消息后异步调用智能体，智能体回复通过SSE流式推送
     *
     * @param vo 提问请求VO {sessionId, sender, content}
     * @return 空响应（智能体回复通过SSE通道返回）
     */
    @PostMapping(value = "/ask", produces = "text/event-stream;charset=UTF-8")
    public SseEmitter ask(@RequestBody ChatRequestVO vo, HttpServletResponse response) {
        Long sessionId = vo.getSessionId();
        AssertUtils.notNull(sessionId, "sessionId不能为空");
        vo.setSender(LoginUtils.getStaffName());
        return chatAsyncService.processAiReplyAsync(vo, response);
    }


}
