package io.omnitracing.observation.ai.controller;

import io.omnitracing.common.base.response.BaseResponse;
import io.omnitracing.observation.ai.dto.chat.MessageRecordPageDTO;
import io.omnitracing.observation.ai.service.AiMessageRecordService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * @date 2026/6/30
 * @description AI对话消息记录接口
 * 提供消息游标分页查询
 */
@RestController
@RequestMapping("/measure/record")
public class AiMessageRecordController {

    @Resource
    private AiMessageRecordService aiMessageRecordService;

    /**
     * 游标分页查询指定会话下的消息列表
     *
     * @param sessionId 会话ID
     * @param cursor    游标（seqNo，传 0 表示从头拉取）
     * @param size      每页条数（默认 20）
     * @return 游标分页结果（list / nextCursor / hasMore）
     */
    @GetMapping("/page")
    public BaseResponse<MessageRecordPageDTO> page(
            @RequestParam Long sessionId,
            @RequestParam(defaultValue = "0") Integer cursor,
            @RequestParam(defaultValue = "20") Integer size) {
        MessageRecordPageDTO result = aiMessageRecordService.listBySessionId(sessionId, cursor, size);
        return BaseResponse.build(result);
    }
}