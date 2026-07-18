package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateUpdateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.app.convert.AppTemplateConvert;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.template.AppTemplateLoader;
import com.wyvern.station.common.template.SchemaValidator;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 功能说明：AppTemplateServiceImpl 单元测试
 * <p>覆盖模板 CRUD、状态变更及内置模板同步的核心路径</p>
 */
@ExtendWith(MockitoExtension.class)
class AppTemplateServiceImplTest {

    @Mock private AppTemplateDaoService appTemplateDaoService;
    @Mock private AppTemplateConvert    appTemplateConvert;
    @Mock private SchemaValidator       schemaValidator;
    @Mock private AppTemplateLoader     appTemplateLoader;

    @InjectMocks
    private AppTemplateServiceImpl service;

    // ──────────────────────────────────────────────────────────────────────
    // getById
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getById: 记录不存在 → 抛出 404")
    void getById_notFound_throws404() {
        when(appTemplateDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.getById(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("getById: 记录存在 → 返回 VO")
    void getById_found_returnsResponse() {
        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setId(1L);
        AppTemplateResponse response = new AppTemplateResponse();
        when(appTemplateDaoService.getById(1L)).thenReturn(entity);
        when(appTemplateConvert.toResponse(entity)).thenReturn(response);

        AppTemplateResponse result = service.getById(1L);

        assertThat(result).isSameAs(response);
    }

    // ──────────────────────────────────────────────────────────────────────
    // getByTemplateKey
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getByTemplateKey: key 不存在 → 抛出 404")
    void getByTemplateKey_notFound_throws404() {
        when(appTemplateDaoService.findByTemplateKey("unknown")).thenReturn(null);

        assertThatThrownBy(() -> service.getByTemplateKey("unknown"))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("getByTemplateKey: key 存在 → 返回 VO")
    void getByTemplateKey_found_returnsResponse() {
        AppTemplateEntity entity = new AppTemplateEntity();
        AppTemplateResponse response = new AppTemplateResponse();
        when(appTemplateDaoService.findByTemplateKey("my-key")).thenReturn(entity);
        when(appTemplateConvert.toResponse(entity)).thenReturn(response);

        AppTemplateResponse result = service.getByTemplateKey("my-key");

        assertThat(result).isSameAs(response);
    }

    // ──────────────────────────────────────────────────────────────────────
    // create
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("create: templateKey 重复 → 抛出 409")
    void create_duplicateKey_throws409() {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setTemplateKey("dup-key");
        req.setName("Test");
        when(appTemplateDaoService.findByTemplateKey("dup-key")).thenReturn(new AppTemplateEntity());

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(409);
    }

    @Test
    @DisplayName("create: templateYaml 中 schema 非法 → 抛出 400")
    void create_invalidSchema_throws400() {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setTemplateKey("new-key");
        req.setName("Test");
        req.setCategory("cat");
        req.setTemplateYaml("{invalid}");

        when(appTemplateDaoService.findByTemplateKey("new-key")).thenReturn(null);
        doThrow(new IllegalArgumentException("bad schema"))
                .when(schemaValidator).validateOrThrow("{invalid}");

        assertThatThrownBy(() -> service.create(req))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("create: 合法请求且无版本 → 自动填充 1.0.0 并插入")
    void create_noVersion_defaultsTo100() {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setTemplateKey("new-key");
        req.setName("Test Template");

        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setTemplateKey("new-key");
        AppTemplateResponse response = new AppTemplateResponse();

        when(appTemplateDaoService.findByTemplateKey("new-key")).thenReturn(null);
        when(appTemplateConvert.toEntity(req)).thenReturn(entity);
        when(appTemplateDaoService.insert(entity)).thenReturn(entity);
        when(appTemplateConvert.toResponse(entity)).thenReturn(response);

        AppTemplateResponse result = service.create(req);

        assertThat(result).isSameAs(response);
        assertThat(entity.getVersion()).isEqualTo("1.0.0");
        verify(appTemplateDaoService).insert(entity);
    }

    @Test
    @DisplayName("create: 已指定版本 → 保留原版本")
    void create_withVersion_keepsVersion() {
        AppTemplateCreateRequest req = new AppTemplateCreateRequest();
        req.setTemplateKey("v2-key");
        req.setName("V2 Template");

        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setTemplateKey("v2-key");
        entity.setVersion("2.1.0");
        AppTemplateResponse response = new AppTemplateResponse();

        when(appTemplateDaoService.findByTemplateKey("v2-key")).thenReturn(null);
        when(appTemplateConvert.toEntity(req)).thenReturn(entity);
        when(appTemplateDaoService.insert(entity)).thenReturn(entity);
        when(appTemplateConvert.toResponse(entity)).thenReturn(response);

        service.create(req);

        assertThat(entity.getVersion()).isEqualTo("2.1.0");
    }

    // ──────────────────────────────────────────────────────────────────────
    // update
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("update: 记录不存在 → 抛出 404")
    void update_notFound_throws404() {
        when(appTemplateDaoService.getById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.update(99L, new AppTemplateUpdateRequest()))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("update: 正常更新名称 → 调用 updateById")
    void update_success_callsUpdateById() {
        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setId(1L);
        AppTemplateUpdateRequest req = new AppTemplateUpdateRequest();
        req.setName("New Name");

        when(appTemplateDaoService.getById(1L)).thenReturn(entity);

        service.update(1L, req);

        verify(appTemplateDaoService).updateById(eq(1L), any(AppTemplateEntity.class));
        assertThat(entity.getName()).isEqualTo("New Name");
    }

    // ──────────────────────────────────────────────────────────────────────
    // changeStatus
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("changeStatus: 非法状态 → 抛出 400")
    void changeStatus_invalidStatus_throws400() {
        assertThatThrownBy(() -> service.changeStatus(1L, "unknown"))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);

        verifyNoInteractions(appTemplateDaoService);
    }

    @Test
    @DisplayName("changeStatus: 记录不存在 → 抛出 404")
    void changeStatus_notFound_throws404() {
        when(appTemplateDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.changeStatus(1L, "active"))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("changeStatus: 设置 inactive → 状态更新并调用 updateById")
    void changeStatus_setInactive_updatesStatus() {
        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setId(1L);
        entity.setStatus("active");
        when(appTemplateDaoService.getById(1L)).thenReturn(entity);

        service.changeStatus(1L, "inactive");

        assertThat(entity.getStatus()).isEqualTo("inactive");
        verify(appTemplateDaoService).updateById(eq(1L), any(AppTemplateEntity.class));
    }

    // ──────────────────────────────────────────────────────────────────────
    // deleteById
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deleteById: 记录不存在 → 抛出 404")
    void deleteById_notFound_throws404() {
        when(appTemplateDaoService.getById(1L)).thenReturn(null);

        assertThatThrownBy(() -> service.deleteById(1L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("deleteById: 记录存在 → 调用 deleteById")
    void deleteById_success_callsDelete() {
        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setId(1L);
        when(appTemplateDaoService.getById(1L)).thenReturn(entity);

        service.deleteById(1L);

        verify(appTemplateDaoService).deleteById(1L);
    }

    // ──────────────────────────────────────────────────────────────────────
    // syncBuiltinTemplates
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("syncBuiltinTemplates: 全为新模板 → 插入并返回数量")
    void syncBuiltinTemplates_allNew_insertsAll() throws Exception {
        Map<String, Object> tmpl = Map.of(
                "templateKey", "tmpl-1",
                "name", "Template One",
                "category", "AI服务",
                "version", "1.0.0"
        );
        when(appTemplateLoader.loadAll()).thenReturn(List.of(tmpl));
        when(appTemplateDaoService.findByTemplateKeys(List.of("tmpl-1"))).thenReturn(List.of());
        when(appTemplateDaoService.insertBatch(any())).thenReturn(List.of(new AppTemplateEntity()));

        int count = service.syncBuiltinTemplates(false);

        assertThat(count).isEqualTo(1);
        verify(appTemplateDaoService).insertBatch(any());
    }

    @Test
    @DisplayName("syncBuiltinTemplates: 已存在模板，force=false → 跳过，不重复插入")
    void syncBuiltinTemplates_existing_skipsInsert() throws Exception {
        AppTemplateEntity existing = new AppTemplateEntity();
        existing.setTemplateKey("existing-key");
        Map<String, Object> tmpl = Map.of("templateKey", "existing-key");
        when(appTemplateLoader.loadAll()).thenReturn(List.of(tmpl));
        when(appTemplateDaoService.findByTemplateKeys(List.of("existing-key"))).thenReturn(List.of(existing));

        int count = service.syncBuiltinTemplates(false);

        assertThat(count).isZero();
        verify(appTemplateDaoService, never()).insertBatch(any());
        verify(appTemplateDaoService, never()).updateById(any(), any());
    }

    @Test
    @DisplayName("syncBuiltinTemplates: templateKey 为空 → 跳过该条目")
    void syncBuiltinTemplates_noTemplateKey_skipsEntry() throws Exception {
        Map<String, Object> tmpl = Map.of("name", "No Key Template");
        when(appTemplateLoader.loadAll()).thenReturn(List.of(tmpl));
        when(appTemplateDaoService.findByTemplateKeys(List.of())).thenReturn(List.of());

        int count = service.syncBuiltinTemplates(false);

        assertThat(count).isZero();
        verify(appTemplateDaoService, never()).insertBatch(any());
    }

    @Test
    @DisplayName("syncBuiltinTemplates: loadAll 异常 → 抛出 500")
    void syncBuiltinTemplates_loaderThrows_returnZero() throws Exception {
        when(appTemplateLoader.loadAll()).thenThrow(new RuntimeException("load failed"));

        assertThatThrownBy(() -> service.syncBuiltinTemplates(false))
                .isInstanceOf(HttpMessageException.class);
    }
}
