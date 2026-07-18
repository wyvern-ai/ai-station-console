package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.response.SystemConfigResponse;
import com.wyvern.station.app.service.AppTemplateService;
import com.wyvern.station.app.service.SystemConfigService;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：SystemController Web 层集成测试（MockMvc）
 */
@WebMvcTest(SystemController.class)
class SystemControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AppTemplateService appTemplateService;

    @MockBean
    private SystemConfigService systemConfigService;

    @MockBean
    private UserContextInterceptor userContextInterceptor;

    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/system/info
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /system/info → 200 返回系统信息")
    void getSystemInfo_returns200() throws Exception {
        mockMvc.perform(get("/api/v1/system/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("AI Station Console"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/system/sync-templates
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /system/sync-templates → 200 返回同步数量")
    void syncBuiltinTemplates_returns200() throws Exception {
        when(appTemplateService.syncBuiltinTemplates(false)).thenReturn(3);

        mockMvc.perform(post("/api/v1/system/sync-templates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.syncedCount").value(3))
                .andExpect(jsonPath("$.message").value("同步完成"));
    }

    @Test
    @DisplayName("POST /system/sync-templates 同步失败 → 500")
    void syncBuiltinTemplates_failure_returns500() throws Exception {
        when(appTemplateService.syncBuiltinTemplates(false))
                .thenThrow(new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR,
                        CommonExceptionEnum.INTERNAL_ERROR));

        mockMvc.perform(post("/api/v1/system/sync-templates"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error.code").value("COMMON.500"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/system/configs
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /system/configs → 200 返回配置列表")
    void listConfigs_returns200() throws Exception {
        SystemConfigResponse vo = new SystemConfigResponse();
        vo.setConfigKey("alert.cpu.threshold");
        vo.setConfigValue("90");
        when(systemConfigService.listAll()).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/v1/system/configs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].configKey").value("alert.cpu.threshold"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // PUT /api/v1/system/configs/{configKey}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("PUT /system/configs/{key} 合法请求 → 204")
    void updateConfig_valid_returns204() throws Exception {
        when(systemConfigService.existsByKey("alert.cpu.threshold")).thenReturn(true);

        mockMvc.perform(put("/api/v1/system/configs/alert.cpu.threshold")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("configValue", "85"))))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("PUT /system/configs/{key} configValue 为空 → 400 返回 error JSON")
    void updateConfig_blankValue_returns400WithErrorBody() throws Exception {
        mockMvc.perform(put("/api/v1/system/configs/alert.cpu.threshold")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("configValue", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("COMMON.400"));
    }

    @Test
    @DisplayName("PUT /system/configs/{key} key 不存在 → 404 返回 error JSON")
    void updateConfig_keyNotFound_returns404WithErrorBody() throws Exception {
        when(systemConfigService.existsByKey("no.such.key")).thenReturn(false);

        mockMvc.perform(put("/api/v1/system/configs/no.such.key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("configValue", "value"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("COMMON.404"));
    }
}
