//package io.omnitracing.observation.ai.service.diagnosis.client;
//
//import io.omnitracing.observation.ai.entity.DiagnosisConversationPO;
//import io.omnitracing.observation.ai.facade.enums.ConversationType;
//import io.omnitracing.observation.ai.mapper.DiagnosisConversationMapper;
//import io.omnitracing.observation.ai.config.DiagnosisAppConfig;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.Test;
//import org.mockito.ArgumentCaptor;
//
//import java.lang.reflect.Field;
//
//import static org.junit.jupiter.api.Assertions.*;
//import static org.mockito.Mockito.*;
//
///**
// * {@link DiagnosisConversationService} 单元测试,覆盖 Knot conversation_id/session_id/message_id
// * 解析回填与 conversation_type 持久化。
// *
// * <p>JUnit 5 + Mockito,无 Spring 上下文,无真实 DB。</p>
// */
//class DiagnosisConversationServiceTest {
//
//    private DiagnosisConversationMapper conversationMapper;
//    private DiagnosisAppConfig diagnosisAppConfig;
//    private DiagnosisConversationService service;
//
//    @BeforeEach
//    void setUp() {
//        conversationMapper = mock(DiagnosisConversationMapper.class);
//        diagnosisAppConfig = mock(DiagnosisAppConfig.class);
//        service = new DiagnosisConversationService();
//        // 手动注入依赖
//        try {
//            Field mapperField = DiagnosisConversationService.class.getDeclaredField("conversationMapper");
//            mapperField.setAccessible(true);
//            mapperField.set(service, conversationMapper);
//            Field configField = DiagnosisConversationService.class.getDeclaredField("diagnosisAppConfig");
//            configField.setAccessible(true);
//            configField.set(service, diagnosisAppConfig);
//        } catch (Exception e) {
//            throw new RuntimeException(e);
//        }
//    }
//
//    // ===== TC-2: TEAM 类型 + message_id 持久化 =====
//
//    @Test
//    void saveConversation_teamType_messageIdPersisted() {
//        when(diagnosisAppConfig.getAgentTeamUser()).thenReturn("system-bot");
//        when(conversationMapper.insert(any())).thenReturn(1);
//
////        service.saveConversation("local-uuid-1", "[]", "system-bot",
////                "knot-msg-001", "knot-conv-123", "knot-sess-456", ConversationType.TEAM);
////
////        ArgumentCaptor<DiagnosisConversationPO> captor = ArgumentCaptor.forClass(DiagnosisConversationPO.class);
////        verify(conversationMapper).insert(captor.capture());
////        DiagnosisConversationPO po = captor.getValue();
////        assertEquals("TEAM", po.getConversationType());
////        assertEquals("knot-msg-001", po.getMessageId());
////        assertEquals("knot-conv-123", po.getKnotConversationId());
////        assertEquals("knot-sess-456", po.getKnotSessionId());
////        assertEquals("system-bot", po.getCreatedBy());
////        assertEquals("local-uuid-1", po.getSessionId());
//    }
//
//    // ===== TC-3: PERSONAL 类型持久化 =====
//
//    @Test
//    void saveConversation_personalType() {
//        when(diagnosisAppConfig.getAgentTeamUser()).thenReturn("system-bot");
//        when(conversationMapper.insert(any())).thenReturn(1);
//
////        service.saveConversation("local-uuid-2", "[]", "realuser",
////                "knot-msg-002", "knot-conv-789", "knot-sess-012", ConversationType.PERSONAL);
//
//        ArgumentCaptor<DiagnosisConversationPO> captor = ArgumentCaptor.forClass(DiagnosisConversationPO.class);
//        verify(conversationMapper).insert(captor.capture());
//        DiagnosisConversationPO po = captor.getValue();
//        assertEquals("PERSONAL", po.getConversationType());
//        assertEquals("knot-msg-002", po.getMessageId());
////        assertEquals("knot-conv-789", po.getKnotConversationId());
//        assertEquals("realuser", po.getCreatedBy());
//    }
//
//    // ===== TC-4: knotSessionId 为 null 时不阻断,仅 WARN =====
//
//    @Test
//    void saveConversation_nullKnotSessionId_doesNotThrow() {
//        when(diagnosisAppConfig.getAgentTeamUser()).thenReturn("system-bot");
//        when(conversationMapper.insert(any())).thenReturn(1);
//
////        assertDoesNotThrow(() -> service.saveConversation(
////                "local-uuid-3", "[{\"type\":\"RUN_STARTED\"}]", "system-bot",
////                "knot-msg-003", "knot-conv-999", null, ConversationType.TEAM));
//
//        ArgumentCaptor<DiagnosisConversationPO> captor = ArgumentCaptor.forClass(DiagnosisConversationPO.class);
//        verify(conversationMapper).insert(captor.capture());
//        DiagnosisConversationPO po = captor.getValue();
////        assertNull(po.getKnotSessionId());
//        assertEquals("knot-conv-999", po.getKnotConversationId());
//        assertEquals("knot-msg-003", po.getMessageId());
//    }
//
//    // ===== TC-5: 完整字段持久化 =====
//
//    @Test
//    void saveConversation_allFieldsPersisted() {
//        when(diagnosisAppConfig.getAgentTeamUser()).thenReturn("team-user");
//        when(conversationMapper.insert(any())).thenReturn(1);
//
//        String json = "[{\"type\":\"TEXT_MESSAGE_CONTENT\",\"rawEvent\":{\"conversation_id\":\"0199abc\",\"message_id\":\"msg001\",\"content\":\"hello\"}}]";
////        service.saveConversation("local-uuid-4", json, "team-user",
////                "msg001", "0199abc", "knot-session-aaa", ConversationType.TEAM);
//
//        ArgumentCaptor<DiagnosisConversationPO> captor = ArgumentCaptor.forClass(DiagnosisConversationPO.class);
//        verify(conversationMapper).insert(captor.capture());
//        DiagnosisConversationPO po = captor.getValue();
//        assertEquals("0199abc", po.getKnotConversationId());
////        assertEquals("knot-session-aaa", po.getKnotSessionId());
//        assertEquals("TEAM", po.getConversationType());
//        assertEquals("msg001", po.getMessageId());
//        assertEquals("local-uuid-4", po.getSessionId());
//        assertEquals(json.length(), po.getContentSize());
//        assertNotNull(po.getFullContent());
//    }
//
//    // ===== TC-1: ConversationContext 新字段可正确 set/get =====
//
//    @Test
//    void conversationContext_knotIds_setAndGet() {
//        ConversationContext ctx = ConversationContext.builder()
//                .conversationId("local-uuid")
//                .chatUser("tester")
//                .build();
//
//        // 模拟 dispatchEvent 中回填
//        ctx.setMessageId("knot-msg-from-sse");
//
//        assertEquals("knot-msg-from-sse", ctx.getMessageId());
//        assertEquals("local-uuid", ctx.getConversationId());
//    }
//
//    // ===== conversationType 枚举验证 =====
//
//    @Test
//    void conversationType_codeValues() {
//        assertEquals("TEAM", ConversationType.TEAM.getCode());
//        assertEquals("PERSONAL", ConversationType.PERSONAL.getCode());
//    }
//}
