package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.app.service.AlertService;
import com.wyvern.station.common.enumeration.AlertExceptionEnum;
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

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.anyBoolean;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * 功能说明：AlertController Web 层集成测试（MockMvc）
 * <p>使用 {@link WebMvcTest} 仅加载 Web 层，Service 层以 Mock 替代，
 * 验证路由正确性、HTTP 状态码映射及 JSON 响应结构</p>
 */
@WebMvcTest(AlertController.class)
class AlertControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AlertService alertService;

    /** WebMvcConfig 依赖此 Bean；Mock 后 preHandle 默认返回 false，需在 setUp 中打桩 */
    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/alerts/rules/page
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /rules/page → 200 返回分页 VO")
    void getRulesPage_returns200() throws Exception {
        PageResponse<AlertRuleResponse> page = buildEmptyPage();
        when(alertService.getRulesPage(anyInt(), anyInt(), anyString(), anyString()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/alerts/rules/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/alerts/rules/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /rules/{id} 规则存在 → 200")
    void getRuleById_found_returns200() throws Exception {
        AlertRuleResponse response = new AlertRuleResponse();
        response.setId(1L);
        response.setName("High Memory");
        when(alertService.getRuleById(1L)).thenReturn(response);

        mockMvc.perform(get("/api/v1/alerts/rules/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("High Memory"));
    }

    @Test
    @DisplayName("GET /rules/{id} 规则不存在 → 404")
    void getRuleById_notFound_returns404() throws Exception {
        when(alertService.getRuleById(99L))
                .thenThrow(new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/alerts/rules/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("ALERT.1101"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/alerts/rules
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /rules 合法请求 → 201 返回新建规则")
    void createRule_valid_returns201() throws Exception {
        AlertRuleCreateRequest req = new AlertRuleCreateRequest();
        req.setName("CPU High");
        req.setRuleType("MEMORY_HIGH");

        AlertRuleResponse response = new AlertRuleResponse();
        response.setId(10L);
        response.setName("CPU High");
        when(alertService.createRule(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/alerts/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10));
    }

    @Test
    @DisplayName("POST /rules 规则名已存在 → 409")
    void createRule_duplicateName_returns409() throws Exception {
        AlertRuleCreateRequest req = new AlertRuleCreateRequest();
        req.setName("CPU High");
        req.setRuleType("MEMORY_HIGH");
        when(alertService.createRule(any()))
                .thenThrow(new HttpMessageException(HttpStatus.CONFLICT, AlertExceptionEnum.RULE_NAME_EXISTS));

        mockMvc.perform(post("/api/v1/alerts/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("ALERT.1104"));
    }

    @Test
    @DisplayName("POST /rules name 为空 → 400 校验失败")
    void createRule_blankName_returns400() throws Exception {
        AlertRuleCreateRequest req = new AlertRuleCreateRequest();
        req.setName("");
        req.setRuleType("MEMORY_HIGH");

        mockMvc.perform(post("/api/v1/alerts/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // PATCH /api/v1/alerts/rules/{id}/toggle
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PATCH /rules/{id}/toggle 规则存在 → 204")
    void toggleRule_exists_returns204() throws Exception {
        mockMvc.perform(patch("/api/v1/alerts/rules/1/toggle")
                        .param("enabled", "false"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PATCH /rules/{id}/toggle 规则不存在 → 404")
    void toggleRule_notFound_returns404() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND))
                .when(alertService).toggleRule(anyLong(), anyBoolean());

        mockMvc.perform(patch("/api/v1/alerts/rules/99/toggle")
                        .param("enabled", "true"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // DELETE /api/v1/alerts/rules/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /rules/{id} 规则存在 → 204")
    void deleteRule_exists_returns204() throws Exception {
        mockMvc.perform(delete("/api/v1/alerts/rules/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /rules/{id} 规则不存在 → 404")
    void deleteRule_notFound_returns404() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.RULE_NOT_FOUND))
                .when(alertService).deleteRule(99L);

        mockMvc.perform(delete("/api/v1/alerts/rules/99"))
                .andExpect(status().isNotFound());
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/alerts/events/page
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /events/page → 200 返回分页 VO")
    void getEventsPage_returns200() throws Exception {
        when(alertService.getEventsPage(anyInt(), anyInt(), any(), anyString(), anyString()))
                .thenReturn(buildEmptyEventPage());

        mockMvc.perform(get("/api/v1/alerts/events/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    @DisplayName("GET /events/page status 非法值 → 400 校验失败")
    void getEventsPage_invalidStatus_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/alerts/events/page")
                        .param("status", "INVALID_STATUS"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /events/page orderDirection 非法值 → 400 校验失败")
    void getEventsPage_invalidOrderDirection_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/alerts/events/page")
                        .param("orderDirection", "ASCENDING"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /rules/page orderDirection 非法值 → 400 校验失败")
    void getRulesPage_invalidOrderDirection_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/alerts/rules/page")
                        .param("orderDirection", "DESCENDING"))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/alerts/events/firing
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /events/firing → 200 返回告警列表")
    void listFiringEvents_returns200() throws Exception {
        AlertEventResponse event = new AlertEventResponse();
        event.setId(1L);
        event.setStatus("firing");
        when(alertService.listFiringEvents()).thenReturn(List.of(event));

        mockMvc.perform(get("/api/v1/alerts/events/firing"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("firing"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/alerts/events/{id}/resolve
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /events/{id}/resolve 事件存在 → 204")
    void resolveEvent_exists_returns204() throws Exception {
        mockMvc.perform(post("/api/v1/alerts/events/1/resolve"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("POST /events/{id}/resolve 事件不存在 → 404")
    void resolveEvent_notFound_returns404() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.NOT_FOUND, AlertExceptionEnum.EVENT_NOT_FOUND))
                .when(alertService).resolveEvent(99L);

        mockMvc.perform(post("/api/v1/alerts/events/99/resolve"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("POST /events/{id}/resolve 事件已恢复 → 400")
    void resolveEvent_alreadyResolved_returns400() throws Exception {
        doThrow(new HttpMessageException(HttpStatus.BAD_REQUEST, AlertExceptionEnum.EVENT_ALREADY_RESOLVED))
                .when(alertService).resolveEvent(1L);

        mockMvc.perform(post("/api/v1/alerts/events/1/resolve"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("ALERT.1103"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // helpers
    // ──────────────────────────────────────────────────────────────────────

    private static PageResponse<AlertRuleResponse> buildEmptyPage() {
        PageResponse.Pagination pagination = new PageResponse.Pagination(0, 0, 1, 20, 1);
        return new PageResponse<>(pagination, List.of());
    }

    private static PageResponse<AlertEventResponse> buildEmptyEventPage() {
        PageResponse.Pagination pagination = new PageResponse.Pagination(0, 0, 1, 20, 1);
        return new PageResponse<>(pagination, List.of());
    }
}
