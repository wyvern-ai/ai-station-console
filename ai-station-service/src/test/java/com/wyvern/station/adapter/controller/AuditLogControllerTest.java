package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AuditLogFilter;
import com.wyvern.station.adapter.vo.response.AuditLogResponse;
import com.wyvern.station.app.service.AuditLogService;
import com.wyvern.station.common.response.PageResponse;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：AuditLogController Web 层集成测试（MockMvc）
 */
@WebMvcTest(AuditLogController.class)
class AuditLogControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuditLogService auditLogService;

    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    private PageResponse<AuditLogResponse> emptyPage() {
        PageResponse<AuditLogResponse> page = new PageResponse<>();
        page.setItems(List.of());
        return page;
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/audit-logs/page
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /page → 200 返回分页结果")
    void getPage_noFilter_returns200() throws Exception {
        when(auditLogService.getPage(anyInt(), anyInt(), any(AuditLogFilter.class), anyString(), anyString()))
                .thenReturn(emptyPage());

        mockMvc.perform(get("/api/v1/audit-logs/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    @DisplayName("GET /page?target_type_eq=Deployment → 200 按类型过滤")
    void getPage_withTargetTypeFilter_returns200() throws Exception {
        when(auditLogService.getPage(anyInt(), anyInt(), any(AuditLogFilter.class), anyString(), anyString()))
                .thenReturn(emptyPage());

        mockMvc.perform(get("/api/v1/audit-logs/page")
                        .param("target_type_eq", "Deployment"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("GET /page?orderBy=invalid → 400 排序字段非法")
    void getPage_invalidOrderBy_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs/page")
                        .param("orderBy", "'; DROP TABLE audit_log; --"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /page?orderDirection=invalid → 400 排序方向非法")
    void getPage_invalidOrderDirection_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/audit-logs/page")
                        .param("orderDirection", "INJECT"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("GET /page?orderDirection=asc → 200 正常排序方向")
    void getPage_ascDirection_returns200() throws Exception {
        when(auditLogService.getPage(anyInt(), anyInt(), any(AuditLogFilter.class), anyString(), anyString()))
                .thenReturn(emptyPage());

        mockMvc.perform(get("/api/v1/audit-logs/page")
                        .param("orderDirection", "asc"))
                .andExpect(status().isOk());
    }
}
