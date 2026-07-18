package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.GpuNodeResponse;
import com.wyvern.station.adapter.vo.response.MonitorOverviewResponse;
import com.wyvern.station.adapter.vo.response.PodStatusResponse;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：MonitorController Web 层集成测试（MockMvc）
 * <p>验证监控总览、Pod 指标、GPU 指标接口的路由正确性及响应结构</p>
 */
@WebMvcTest(MonitorController.class)
class MonitorControllerTest {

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
    // GET /api/v1/monitor/overview
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /monitor/overview → 200 返回监控总览 VO")
    void getOverview_returns200() throws Exception {
        MonitorOverviewResponse overview = new MonitorOverviewResponse();
        overview.setTotalDeployments(5);
        overview.setRunningCount(3);
        overview.setActiveAlerts(2);
        when(monitorService.getOverview()).thenReturn(overview);

        mockMvc.perform(get("/api/v1/monitor/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDeployments").value(5))
                .andExpect(jsonPath("$.runningCount").value(3))
                .andExpect(jsonPath("$.activeAlerts").value(2));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/monitor/pods
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /monitor/pods → 200 返回 Pod 状态列表")
    void listPodMetrics_noNamespace_returns200() throws Exception {
        PodStatusResponse pod = new PodStatusResponse();
        pod.setName("my-pod");
        pod.setPhase("Running");
        when(monitorService.listPodMetrics(isNull())).thenReturn(List.of(pod));

        mockMvc.perform(get("/api/v1/monitor/pods"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("my-pod"))
                .andExpect(jsonPath("$[0].phase").value("Running"));
    }

    @Test
    @DisplayName("GET /monitor/pods?namespace=xxx → 200 返回指定命名空间 Pod 列表")
    void listPodMetrics_withNamespace_returns200() throws Exception {
        PodStatusResponse pod = new PodStatusResponse();
        pod.setName("ns-pod");
        pod.setPhase("Pending");
        when(monitorService.listPodMetrics("gpu-ns")).thenReturn(List.of(pod));

        mockMvc.perform(get("/api/v1/monitor/pods").param("namespace", "gpu-ns"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("ns-pod"))
                .andExpect(jsonPath("$[0].phase").value("Pending"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/monitor/gpu
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /monitor/gpu → 200 返回 GPU 节点列表（GpuNodeResponse）")
    void listGpuMetrics_returns200() throws Exception {
        GpuNodeResponse gpu = new GpuNodeResponse();
        gpu.setName("gpu-node-1");
        gpu.setGpuTotal(4);
        gpu.setGpuMaxTempCelsius(72.5);
        when(monitorService.listGpuMetrics()).thenReturn(List.of(gpu));

        mockMvc.perform(get("/api/v1/monitor/gpu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("gpu-node-1"))
                .andExpect(jsonPath("$[0].gpuTotal").value(4))
                .andExpect(jsonPath("$[0].gpuMaxTempCelsius").value(72.5));
    }

    @Test
    @DisplayName("GET /monitor/gpu → 无 GPU 节点时返回空数组")
    void listGpuMetrics_empty_returnsEmptyArray() throws Exception {
        when(monitorService.listGpuMetrics()).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/monitor/gpu"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
