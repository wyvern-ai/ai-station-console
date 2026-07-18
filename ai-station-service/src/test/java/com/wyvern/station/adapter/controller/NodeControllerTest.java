package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.NodeInfoResponse;
import com.wyvern.station.app.service.MonitorService;
import com.wyvern.station.infrastructure.interceptor.UserContextInterceptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：NodeController Web 层集成测试（MockMvc）
 * <p>验证节点信息查询接口的路由正确性及响应结构</p>
 */
@WebMvcTest(NodeController.class)
class NodeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MonitorService monitorService;

    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/nodes
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /nodes → 200 返回节点信息列表")
    void listNodes_returns200() throws Exception {
        NodeInfoResponse node = new NodeInfoResponse();
        node.setName("master-node");
        node.setStatus("Ready");
        node.setCapacity(Map.of("cpu", "8", "memory", "32Gi"));
        node.setCpuUsage("2500m");
        node.setMemoryUsage("12Gi");
        when(monitorService.listNodes()).thenReturn(List.of(node));

        mockMvc.perform(get("/api/v1/nodes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("master-node"))
                .andExpect(jsonPath("$[0].status").value("Ready"))
                .andExpect(jsonPath("$[0].cpuUsage").value("2500m"))
                .andExpect(jsonPath("$[0].memoryUsage").value("12Gi"));
    }

    @Test
    @DisplayName("GET /nodes → 集群无节点时返回空数组")
    void listNodes_empty_returnsEmptyArray() throws Exception {
        when(monitorService.listNodes()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/nodes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
