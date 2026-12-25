package io.omnitracing.observation.observequeryservice.tool.atomic;

import io.omnitracing.observation.observequeryservice.service.TopologyService;
import io.omnitracing.observation.observequeryservice.tool.support.QuerySafetyValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TopologyToolsTest {

    @Mock
    private TopologyService topologyService;

    @Spy
    private QuerySafetyValidator querySafetyValidator = new QuerySafetyValidator();

    @InjectMocks
    private TopologyTools topologyTools;

    @Test
    @DisplayName("服务名或命名空间为空时被安全拦截并返回 Markdown")
    void queryTopology_rejectEmptyService() {
        String md = topologyTools.queryServiceTopology("", "prod", "BOTH");
        assertNotNull(md);
        assertTrue(md.contains("[REJECTED]"));
        assertTrue(md.contains("serviceName"));
        verifyNoInteractions(topologyService);
    }

    @Test
    @DisplayName("双向查询上下游拓扑依赖成功并返回 Markdown 树")
    void queryTopology_bothSuccess() {
        when(topologyService.queryApplicationUpstreamNodes(any())).thenReturn(Collections.singletonList("gateway-svc"));
        when(topologyService.queryApplicationDownstreamNodes(any())).thenReturn(Collections.singletonList("mysql-db"));

        String md = topologyTools.queryServiceTopology("order-svc", "prod", "BOTH");

        assertNotNull(md);
        assertTrue(md.contains("服务依赖拓扑关系: `order-svc` (环境: `prod`)"));
        assertTrue(md.contains("⬆️ 上游调用方 (共 1 个)"));
        assertTrue(md.contains("`gateway-svc`"));
        assertTrue(md.contains("⬇️ 下游被依赖方 (共 1 个)"));
        assertTrue(md.contains("`mysql-db`"));
        verify(topologyService, times(1)).queryApplicationUpstreamNodes(any());
        verify(topologyService, times(1)).queryApplicationDownstreamNodes(any());
    }
}
