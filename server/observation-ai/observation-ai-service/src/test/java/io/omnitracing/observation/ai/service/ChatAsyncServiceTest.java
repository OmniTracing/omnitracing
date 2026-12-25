package io.omnitracing.observation.ai.service;

import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiIncidentAnalysisRecord;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.enums.AnalysisStatusEnum;
import io.omnitracing.observation.ai.enums.ChatTypeEnum;
import io.omnitracing.observation.ai.enums.StreamEventType;
import io.omnitracing.observation.ai.service.diagnosis.client.RedisStreamPublisher;
import io.omnitracing.observation.ai.service.impl.ChatAsyncService;
import io.omnitracing.observation.ai.vo.req.ChatRequestVO;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatAsyncServiceTest {

    @Test
    void attachStream_sendsSavedMessageIdBeforeRunFinished() {
        ChatAsyncService service = new ChatAsyncService();
        SseService sseService = mock(SseService.class);
        AiMessageRecordService messageRecordService = mock(AiMessageRecordService.class);
        RedisStreamPublisher redisStreamPublisher = mock(RedisStreamPublisher.class);
        AiIncidentAnalysisRecordService analysisRecordService = mock(AiIncidentAnalysisRecordService.class);

        ReflectionTestUtils.setField(service, "sseService", sseService);
        ReflectionTestUtils.setField(service, "messageRecordService", messageRecordService);
        ReflectionTestUtils.setField(service, "redisStreamPublisher", redisStreamPublisher);
        ReflectionTestUtils.setField(service, "aiIncidentAnalysisRecordService", analysisRecordService);

        ChatRequestVO request = new ChatRequestVO();
        request.setSessionId(101L);
        request.setMsgType(ChatTypeEnum.ATTACH_STREAM.getCode());
        ChatRequestVO.ExtRequestVO ext = new ChatRequestVO.ExtRequestVO();
        ext.setIncidentId("incident-1");
        request.setExt(ext);

        AiIncidentAnalysisRecord analysisRecord = new AiIncidentAnalysisRecord();
        analysisRecord.setAiConversationId("running-conversation-1");
        when(analysisRecordService.getByIncidentId("incident-1")).thenReturn(analysisRecord);

        String textEvent = "{\"type\":\"TEXT_MESSAGE_CONTENT\",\"delta\":\"answer\"}";
        String runFinishedEvent = "{\"type\":\"RUN_FINISHED\"}";
        when(redisStreamPublisher.blockPoll("running-conversation-1", 5))
                .thenReturn(textEvent, runFinishedEvent, AnalysisStatusEnum.DONE.getCode());

        AiMessageRecord savedRecord = new AiMessageRecord();
        savedRecord.setMessageId("local-message-1");
        savedRecord.setSessionId(101L);
        when(messageRecordService.createMessage(any(SaveMessageRequestDTO.class))).thenReturn(savedRecord);

        ReflectionTestUtils.invokeMethod(service, "attachStream", request, "client-sse-1");

        InOrder order = inOrder(sseService, messageRecordService);
        order.verify(sseService).sendToSession("client-sse-1",
                StreamEventType.TEXT_MESSAGE_CONTENT.name(), textEvent);
        order.verify(messageRecordService).createMessage(argThat(dto -> "answer".equals(dto.getContent())));
        order.verify(sseService).sendToSession(eq("client-sse-1"), eq(StreamEventType.CUSTOM.name()),
                argThat(data -> {
                    String json = String.valueOf(data);
                    return json.contains("\"type\":\"CUSTOM\"")
                            && json.contains("\"name\":\"MESSAGE_SAVED\"")
                            && json.contains("\"messageId\":\"local-message-1\"");
                }));
        order.verify(sseService).sendToSession("client-sse-1",
                StreamEventType.RUN_FINISHED.name(), runFinishedEvent);
        order.verify(sseService).complete("client-sse-1");

        verify(sseService, times(1)).sendToSession(eq("client-sse-1"),
                eq(StreamEventType.RUN_FINISHED.name()), any());
    }
}
