package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.GitCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.GitCredentialResponse;
import com.wyvern.station.adapter.vo.response.GitRefsResponse;
import com.wyvern.station.app.service.GitCredentialService;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 功能说明：{@link GitCredentialController} 的 WebMvc 切片测试。
 * <p>Mock {@link GitCredentialService} 与 {@link UserContextInterceptor}，
     * 校验凭据列表、创建、删除及 refs 查询契约。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@WebMvcTest(GitCredentialController.class)
class GitCredentialControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private GitCredentialService gitCredentialService;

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
     * 功能说明：校验按凭据 ID 查询远程分支与 Tag 接口返回 200，且 branches、tags 首项与桩数据一致。
     *
     * @throws Exception MockMvc 请求或断言失败
     */
    @Test
    @DisplayName("GET /api/v1/git-credentials/{id}/refs → 200")
    void refs_returns200() throws Exception {
        GitRefsResponse refs = new GitRefsResponse();
        refs.setBranches(List.of("main", "dev"));
        refs.setTags(List.of("v1.0.0"));
        when(gitCredentialService.listRefs(1L)).thenReturn(refs);

        mockMvc.perform(get("/api/v1/git-credentials/1/refs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.branches[0]").value("main"))
                .andExpect(jsonPath("$.tags[0]").value("v1.0.0"));
    }

    /**
     * 功能说明：校验 Git 凭据列表接口返回 200，且首条记录的 gitUrl 与桩数据一致。
     *
     * @throws Exception MockMvc 请求或断言失败
     */
    @Test
    @DisplayName("GET /api/v1/git-credentials → 200")
    void list_returns200() throws Exception {
        GitCredentialResponse r = new GitCredentialResponse();
        r.setId(2L);
        r.setName("repo");
        r.setGitUrl("https://git.example.com/a/b.git");
        when(gitCredentialService.listAll()).thenReturn(List.of(r));

        mockMvc.perform(get("/api/v1/git-credentials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gitUrl").value("https://git.example.com/a/b.git"));
    }

    /**
     * 功能说明：校验新建 Git 凭据接口在合法 JSON 体下返回 200，且响应 id 与桩一致。
     *
     * @throws Exception 序列化请求体或 MockMvc 断言失败
     */
    @Test
    @DisplayName("POST /api/v1/git-credentials → 200")
    void create_returns200() throws Exception {
        GitCredentialSaveRequest req = new GitCredentialSaveRequest();
        req.setName("g1");
        req.setGitUrl("https://git.example.com/x.git");
        req.setToken("t");

        GitCredentialResponse resp = new GitCredentialResponse();
        resp.setId(3L);
        resp.setName("g1");
        when(gitCredentialService.create(any(GitCredentialSaveRequest.class))).thenReturn(resp);

        mockMvc.perform(post("/api/v1/git-credentials")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(3));
    }

    /**
     * 功能说明：校验删除 Git 凭据接口返回 204，并委托 Service 执行删除。
     *
     * @throws Exception MockMvc 请求或断言失败
     */
    @Test
    @DisplayName("DELETE /api/v1/git-credentials/{id} → 204")
    void delete_returns204() throws Exception {
        doNothing().when(gitCredentialService).delete(5L);

        mockMvc.perform(delete("/api/v1/git-credentials/5"))
                .andExpect(status().isNoContent());
    }
}
