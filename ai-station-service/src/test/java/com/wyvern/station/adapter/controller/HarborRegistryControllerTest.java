package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.HarborRegistrySaveRequest;
import com.wyvern.station.adapter.vo.response.HarborRegistryResponse;
import com.wyvern.station.app.service.HarborRegistryService;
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

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：{@link HarborRegistryController} 的 WebMvc 切片测试。
 * <p>Mock {@link HarborRegistryService} 与 {@link UserContextInterceptor}，校验 Harbor 配置的列表、创建、更新、删除接口契约。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@WebMvcTest(HarborRegistryController.class)
class HarborRegistryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private HarborRegistryService harborRegistryService;

    @MockBean
    private UserContextInterceptor userContextInterceptor;

    /**
     * 功能说明：每个用例执行前放行用户上下文拦截器，避免未登录导致 401。
     *
     * @throws Exception Mockito 桩配置异常
     */
    @BeforeEach
    void setUp() throws Exception {
        when(userContextInterceptor.preHandle(any(), any(), any())).thenReturn(true);
    }

    /**
     * 功能说明：校验 Harbor 配置列表接口返回 200，且首条记录的名称、默认标记与桩数据一致。
     *
     * @throws Exception MockMvc 请求或断言失败
     */
    @Test
    @DisplayName("GET /api/v1/harbor-registries → 200")
    void list_returns200() throws Exception {
        HarborRegistryResponse r = new HarborRegistryResponse();
        r.setId(1L);
        r.setName("默认");
        r.setRegistryUrl("harbor.example.com");
        r.setUsername("robot");
        r.setDefaultFlag(true);
        when(harborRegistryService.listAll()).thenReturn(List.of(r));

        mockMvc.perform(get("/api/v1/harbor-registries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("默认"))
                .andExpect(jsonPath("$[0].defaultFlag").value(true));
    }

    /**
     * 功能说明：校验新建 Harbor 配置接口在合法 JSON 体下返回 200，且响应 id 与桩一致。
     *
     * @throws Exception 序列化请求体或 MockMvc 断言失败
     */
    @Test
    @DisplayName("POST /api/v1/harbor-registries → 200")
    void create_returns200() throws Exception {
        HarborRegistrySaveRequest req = new HarborRegistrySaveRequest();
        req.setName("h1");
        req.setRegistryUrl("https://harbor.example.com");
        req.setUsername("u");
        req.setPassword("p");
        req.setDefaultFlag(false);

        HarborRegistryResponse resp = new HarborRegistryResponse();
        resp.setId(2L);
        resp.setName("h1");
        when(harborRegistryService.create(any(HarborRegistrySaveRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/harbor-registries")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(2));
    }

    /**
     * 功能说明：校验删除 Harbor 配置接口返回 204，并委托 Service 执行删除。
     *
     * @throws Exception MockMvc 请求或断言失败
     */
    @Test
    @DisplayName("DELETE /api/v1/harbor-registries/{id} → 204")
    void delete_returns204() throws Exception {
        doNothing().when(harborRegistryService).delete(3L);

        mockMvc.perform(delete("/api/v1/harbor-registries/3"))
                .andExpect(status().isNoContent());
    }

    /**
     * 功能说明：校验更新 Harbor 配置接口在合法 JSON 体下返回 200，且响应 name 与桩一致。
     *
     * @throws Exception 序列化请求体或 MockMvc 断言失败
     */
    @Test
    @DisplayName("PUT /api/v1/harbor-registries/{id} → 200")
    void update_returns200() throws Exception {
        HarborRegistrySaveRequest req = new HarborRegistrySaveRequest();
        req.setName("h2");
        req.setRegistryUrl("https://h2.example.com");
        req.setUsername("u2");
        req.setDefaultFlag(true);

        HarborRegistryResponse resp = new HarborRegistryResponse();
        resp.setId(4L);
        resp.setName("h2");
        when(harborRegistryService.update(anyLong(), any(HarborRegistrySaveRequest.class))).thenReturn(resp);

        mockMvc.perform(put("/api/v1/harbor-registries/4")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("h2"));
    }
}
