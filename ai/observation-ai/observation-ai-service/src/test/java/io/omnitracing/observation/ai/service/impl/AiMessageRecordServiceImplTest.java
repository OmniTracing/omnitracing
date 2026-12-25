package io.omnitracing.observation.ai.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import io.omnitracing.common.base.exception.BusinessException;
import io.omnitracing.observation.ai.dto.chat.SaveMessageRequestDTO;
import io.omnitracing.observation.ai.entity.AiMessageRecord;
import io.omnitracing.observation.ai.mapper.AiMessageRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AiMessageRecordServiceImplTest {

    private AiMessageRecordMapper mapper;
    private AiMessageRecordServiceImpl service;

    @BeforeEach
    void setUp() throws Exception {
        mapper = mock(AiMessageRecordMapper.class);
        service = new AiMessageRecordServiceImpl();
        Field field = ServiceImpl.class.getDeclaredField("baseMapper");
        field.setAccessible(true);
        field.set(service, mapper);
    }

    @Test
    void createMessage_returnsPersistedRecord() {
        SaveMessageRequestDTO request = buildRequest();
        when(mapper.getNextSeqNo(101L)).thenReturn(3);
        when(mapper.insert(any(AiMessageRecord.class))).thenReturn(1);

        AiMessageRecord record = service.createMessage(request);

        assertNotNull(record.getMessageId());
        assertEquals(101L, record.getSessionId());
        assertEquals(3, record.getSeqNo());
        verify(mapper).insert(record);
    }

    @Test
    void createMessage_throwsWhenInsertDoesNotPersistRecord() {
        SaveMessageRequestDTO request = buildRequest();
        when(mapper.getNextSeqNo(101L)).thenReturn(3);
        when(mapper.insert(any(AiMessageRecord.class))).thenReturn(0);

        assertThrows(BusinessException.class, () -> service.createMessage(request));
    }

    private SaveMessageRequestDTO buildRequest() {
        return SaveMessageRequestDTO.builder()
                .sessionId(101L)
                .senderType("AI")
                .sender("Knot")
                .content("answer")
                .build();
    }
}
