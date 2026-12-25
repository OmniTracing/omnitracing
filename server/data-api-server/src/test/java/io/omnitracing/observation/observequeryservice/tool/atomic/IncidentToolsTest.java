package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.service.IncidentService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidentToolsTest {

    @Mock
    private IncidentService incidentService;

    @InjectMocks
    private IncidentTools incidentTools;

    @Test
    @DisplayName("缺少 incidentId 参数时拒绝请求并返回 Markdown")
    void getIncidentDetail_rejectEmptyId() {
        String md = incidentTools.getIncidentDetail("");
        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("incidentId"));
        verifyNoInteractions(incidentService);
    }

    @Test
    @DisplayName("成功拉取故障单详情并返回 Markdown 卡片")
    void getIncidentDetail_success() {
        Map<String, Object> mockInfo = Map.of("incidentId", "INC-001", "service", "order-svc");
        when(incidentService.getIncidentInfo("INC-001")).thenReturn(mockInfo);

        String md = incidentTools.getIncidentDetail("INC-001");
        assertNotNull(md);
        assertTrue(md.contains("故障单详情: `INC-001`"));
        assertTrue(md.contains("order-svc"));
        assertTrue(md.contains("investigate_incident"));
        verify(incidentService, times(1)).getIncidentInfo("INC-001");
    }
}
