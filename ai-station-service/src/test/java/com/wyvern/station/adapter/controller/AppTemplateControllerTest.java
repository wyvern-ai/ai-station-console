package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.app.service.AppTemplateService;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.interceptor.UserContextInterceptor;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Collections;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：AppTemplateController Web 层集成测试（MockMvc）
 * <p>验证模板 CRUD、分页查询、启用禁用等接口的路由正确性、HTTP 状态码及 JSON 结构</p>
 */
@WebMvcTest(AppTemplateController.class)
class AppTemplateControllerTest {

    /** 满足 SchemaValidator 的最小合法统一模板 YAML（metadata + schema + manifests） */
    private static final String MINIMAL_VALID_TEMPLATE_YAML = """
            metadata:
              resourceType: Deployment
            schema:
              type: object
            manifests: |
              ---
              apiVersion: v1
              kind: Service
              metadata:
                name: x
            """;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AppTemplateService appTemplateService;

    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/app-templates/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /app-templates/{id} → 200 返回模板详情")
    void getById_found_returns200() throws Exception {
        AppTemplateResponse resp = buildTemplate(1L, "redis", "Redis");
        when(appTemplateService.getById(1L)).thenReturn(resp);

        mockMvc.perform(get("/api/v1/app-templates/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.templateKey").value("redis"))
                .andExpect(jsonPath("$.name").value("Redis"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/app-templates/page
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /app-templates/page → 200 返回分页结果")
    void getPage_returns200() throws Exception {
        PageResponse<AppTemplateResponse> page = new PageResponse<>();
        page.setItems(List.of(buildTemplate(1L, "redis", "Redis")));
        PageResponse.Pagination p = new PageResponse.Pagination();
        p.setTotalItems(1);
        p.setTotalPages(1);
        p.setPage(1);
        p.setSize(20);
        p.setNextPage(1);
        page.setPagination(p);
        when(appTemplateService.getPage(anyInt(), anyInt(), anyString(), anyString(), any()))
                .thenReturn(page);

        mockMvc.perform(get("/api/v1/app-templates/page"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].templateKey").value("redis"));
    }

    @Test
    @DisplayName("GET /app-templates/page?orderDirection=INVALID → 400 校验失败")
    void getPage_invalidOrderDirection_returns400() throws Exception {
        mockMvc.perform(get("/api/v1/app-templates/page")
                        .param("orderDirection", "INVALID"))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/app-templates/list/active
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /app-templates/list/active → 200 返回启用模板列表")
    void listActive_returns200() throws Exception {
        when(appTemplateService.listActive())
                .thenReturn(List.of(buildTemplate(2L, "pytorch", "PyTorch")));

        mockMvc.perform(get("/api/v1/app-templates/list/active"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].templateKey").value("pytorch"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/app-templates
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /app-templates 请求合法 → 201 返回创建后的模板")
    void create_valid_returns201() throws Exception {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setTemplateKey("mysql");
        req.setName("MySQL");
        req.setCategory("database");
        req.setTemplateYaml(MINIMAL_VALID_TEMPLATE_YAML);

        AppTemplateResponse resp = buildTemplate(10L, "mysql", "MySQL");
        when(appTemplateService.create(any())).thenReturn(resp);

        mockMvc.perform(post("/api/v1/app-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.templateKey").value("mysql"));
    }

    @Test
    @DisplayName("POST /app-templates templateKey 为空 → 400 校验失败")
    void create_missingTemplateKey_returns400() throws Exception {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setName("MySQL");
        req.setCategory("database");
        req.setTemplateYaml(MINIMAL_VALID_TEMPLATE_YAML);

        mockMvc.perform(post("/api/v1/app-templates")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isBadRequest());
    }

    // ──────────────────────────────────────────────────────────────────────
    // PATCH /api/v1/app-templates/{id}/status
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PATCH /app-templates/{id}/status → 204")
    void changeStatus_returns204() throws Exception {
        doNothing().when(appTemplateService).changeStatus(anyLong(), anyString());

        mockMvc.perform(patch("/api/v1/app-templates/1/status")
                        .param("status", "inactive"))
                .andExpect(status().isNoContent());
    }

    // ──────────────────────────────────────────────────────────────────────
    // DELETE /api/v1/app-templates/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("DELETE /app-templates/{id} → 204")
    void delete_returns204() throws Exception {
        doNothing().when(appTemplateService).deleteById(anyLong());

        mockMvc.perform(delete("/api/v1/app-templates/1"))
                .andExpect(status().isNoContent());
    }

    // ──────────────────────────────────────────────────────────────────────
    // 工具方法
    // ──────────────────────────────────────────────────────────────────────

    private AppTemplateResponse buildTemplate(Long id, String key, String name) {
        AppTemplateResponse resp = new AppTemplateResponse();
        resp.setId(id);
        resp.setTemplateKey(key);
        resp.setName(name);
        resp.setCategory("infra");
        resp.setStatus("active");
        return resp;
    }

    private PageResponse<AppTemplateResponse> buildEmptyPage() {
        PageResponse<AppTemplateResponse> page = new PageResponse<>();
        page.setItems(Collections.emptyList());
        PageResponse.Pagination p = new PageResponse.Pagination();
        p.setTotalItems(0);
        p.setTotalPages(0);
        p.setPage(1);
        p.setSize(20);
        p.setNextPage(1);
        page.setPagination(p);
        return page;
    }
}
