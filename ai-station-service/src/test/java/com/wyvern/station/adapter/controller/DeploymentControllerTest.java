package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.adapter.vo.response.DeploymentResponse;
import com.wyvern.station.adapter.vo.response.K8sEventResponse;
import com.wyvern.station.app.service.DeploymentService;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.interceptor.UserContextInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 功能说明：DeploymentController Web 层集成测试（MockMvc）
 * <p>使用 {@link WebMvcTest} 仅加载 Web 层，验证路由正确性、HTTP 状态码映射及 JSON 结构</p>
 */
@WebMvcTest(DeploymentController.class)
class DeploymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private DeploymentService deploymentService;

    /** WebMvcConfig 依赖此 Bean；Mock 后 preHandle 默认返回 false，需在 setUp 中打桩 */
    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/deployments/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /{id} 部署存在 → 200 返回详情")
    void getById_found_returns200() throws Exception {
        DeploymentDetailResponse detail = new DeploymentDetailResponse();
        detail.setId(1L);
        detail.setInstanceName("my-service");
        detail.setStatus("Running");
        when(deploymentService.getById(1L)).thenReturn(detail);

        mockMvc.perform(get("/api/v1/deployments/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.instanceName").value("my-service"))
                .andExpect(jsonPath("$.status").value("Running"));
    }

    @Test
    @DisplayName("GET /{id} 部署不存在 → 404")
    void getById_notFound_returns404() throws Exception {
        when(deploymentService.getById(99L))
                .thenThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                        DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND));

        mockMvc.perform(get("/api/v1/deployments/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1101"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/deployments/page
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /page → 200 返回分页列表")
    void getPage_returns200() throws Exception {
        PageResponse.Pagination pagination = new PageResponse.Pagination(0L, 0, 1, 20, 1);
        PageResponse<DeploymentResponse> page = new PageResponse<>(pagination, List.of());
        when(deploymentService.getPage(anyInt(), anyInt(), anyString(), anyString(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/deployments/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    @DisplayName("GET /page orderBy 非法字符 → 400")
    void getPage_invalidOrderBy_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/deployments/page")
                        .param("orderBy", "'; DROP TABLE deployments;--"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /page orderDirection 非法值 → 400")
    void getPage_invalidOrderDirection_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/deployments/page")
                        .param("orderDirection", "INVALID"))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/deployments
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST / 合法请求 → 201 返回部署详情")
    void deploy_valid_returns201() throws Exception {
        DeploymentCreateRequest req = buildValidDeployRequest();
        DeploymentDetailResponse detail = new DeploymentDetailResponse();
        detail.setId(10L);
        detail.setInstanceName(req.getInstanceName());
        when(deploymentService.deploy(any())).thenReturn(detail);

        mockMvc.perform(post("/api/v1/deployments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    @DisplayName("POST / instanceName 为空 → 400 校验失败")
    void deploy_blankInstanceName_returns400() throws Exception {
        DeploymentCreateRequest req = buildValidDeployRequest();
        req.setInstanceName("");

        mockMvc.perform(post("/api/v1/deployments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST / 模板不存在 → 404")
    void deploy_templateNotFound_returns404() throws Exception {
        when(deploymentService.deploy(any()))
                .thenThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                        DeploymentExceptionEnum.TEMPLATE_NOT_FOUND));

        mockMvc.perform(post("/api/v1/deployments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1104"));
    }

    @Test
    @DisplayName("POST / 实例名称已存在 → 409")
    void deploy_instanceNameConflict_returns409() throws Exception {
        when(deploymentService.deploy(any()))
                .thenThrow(new HttpMessageException(HttpStatus.CONFLICT,
                        DeploymentExceptionEnum.INSTANCE_NAME_EXISTS));

        mockMvc.perform(post("/api/v1/deployments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1102"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // DELETE /api/v1/deployments/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /{id} → 204")
    void delete_exists_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/deployments/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /{id} 部署不存在 → 404")
    void delete_notFound_returns404() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND))
                .when(deploymentService).delete(99L);

        mockMvc.perform(delete("/api/v1/deployments/99"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/deployments/{id}/restart
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /{id}/restart → 204")
    void restart_running_returns204() throws Exception {
        mockMvc.perform(post("/api/v1/deployments/1/restart"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("POST /{id}/restart 非运行状态 → 400")
    void restart_notRunning_returns400() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.BAD_REQUEST,
                DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING))
                .when(deploymentService).restart(anyLong());

        mockMvc.perform(post("/api/v1/deployments/1/restart"))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/deployments/{id}/scale
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /{id}/scale replicas=3 → 204")
    void scale_valid_returns204() throws Exception {
        mockMvc.perform(post("/api/v1/deployments/1/scale")
                        .param("replicas", "3"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("POST /{id}/scale replicas=0 → 400 参数越界")
    void scale_invalidReplicas_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/deployments/1/scale")
                        .param("replicas", "0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("POST /{id}/scale replicas=11 → 400 参数越界")
    void scale_overLimit_returns400() throws Exception {
        mockMvc.perform(post("/api/v1/deployments/1/scale")
                        .param("replicas", "11"))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/deployments/{id}/sync-status
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /{id}/sync-status → 200 返回最新状态")
    void syncStatus_returns200() throws Exception {
        when(deploymentService.syncStatus(1L)).thenReturn("Running");

        mockMvc.perform(post("/api/v1/deployments/1/sync-status"))
                .andExpect(status().isOk())
                .andExpect(content().string("Running"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/deployments/{id}/events
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /{id}/events → 200 返回事件列表")
    void listEvents_returns200() throws Exception {
        K8sEventResponse event = new K8sEventResponse();
        event.setType("Normal");
        event.setReason("Pulled");
        event.setMessage("image pulled");
        event.setLastTimestamp("2026-03-27T10:00:00Z");
        event.setCount(1);
        when(deploymentService.listEvents(1L)).thenReturn(List.of(event));

        mockMvc.perform(get("/api/v1/deployments/1/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reason").value("Pulled"));
    }

    @Test
    @DisplayName("GET /{id}/events 部署不存在 → 404")
    void listEvents_notFound_returns404() throws Exception {
        when(deploymentService.listEvents(99L))
                .thenThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                        DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND));

        mockMvc.perform(get("/api/v1/deployments/99/events"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("GET /{id}/events K8s API 不可用 → 503")
    void listEvents_k8sApiUnavailable_returns503() throws Exception {
        when(deploymentService.listEvents(1L))
                .thenThrow(new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE,
                        DeploymentExceptionEnum.K8S_QUERY_FAILED));

        mockMvc.perform(get("/api/v1/deployments/1/events"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1110"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/deployments/preview
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /preview 合法请求 → 200 返回 YAML 列表")
    void preview_valid_returns200() throws Exception {
        when(deploymentService.previewYaml(any()))
                .thenReturn(List.of("apiVersion: apps/v1\nkind: Deployment\n"));

        mockMvc.perform(post("/api/v1/deployments/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").isString());
    }

    @Test
    @DisplayName("POST /preview 模板不存在 → 404")
    void preview_templateNotFound_returns404() throws Exception {
        when(deploymentService.previewYaml(any()))
                .thenThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                        DeploymentExceptionEnum.TEMPLATE_NOT_FOUND));

        mockMvc.perform(post("/api/v1/deployments/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // PUT /api/v1/deployments/{id}/config
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /{id}/config → 204")
    void applyConfig_valid_returns204() throws Exception {
        mockMvc.perform(put("/api/v1/deployments/1/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PUT /{id}/config 部署不存在 → 404")
    void applyConfig_notFound_returns404() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.NOT_FOUND,
                DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND))
                .when(deploymentService).applyConfig(anyLong(), any());

        mockMvc.perform(put("/api/v1/deployments/99/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("PUT /{id}/config 部署处于 Stopped 状态 → 400")
    void applyConfig_stoppedDeployment_returns400() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.BAD_REQUEST,
                DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING))
                .when(deploymentService).applyConfig(anyLong(), any());

        mockMvc.perform(put("/api/v1/deployments/1/config")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1103"));
    }

    @Test
    @DisplayName("POST /preview 模板已禁用（inactive）→ 400")
    void preview_inactiveTemplate_returns400() throws Exception {
        when(deploymentService.previewYaml(any()))
                .thenThrow(new HttpMessageException(HttpStatus.BAD_REQUEST,
                        DeploymentExceptionEnum.TEMPLATE_INACTIVE));

        mockMvc.perform(post("/api/v1/deployments/preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(buildValidDeployRequest())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("DEPLOY.1105"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // helpers
    // ──────────────────────────────────────────────────────────────────────

    private static DeploymentCreateRequest buildValidDeployRequest() {
        DeploymentCreateRequest req = new DeploymentCreateRequest();
        req.setInstanceName("my-service");
        req.setNamespace("platform");
        req.setTemplateKey("pytorch-train");
        req.setReplicas(1);
        req.setConfig(Map.of());
        return req;
    }
}
