package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.app.convert.DeploymentConvert;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator;
import com.wyvern.station.infrastructure.k8s.generator.K8sResourceGeneratorRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * 功能说明：DeploymentServiceImpl 单元测试
 * <p>覆盖部署生命周期关键路径：deploy / delete / getById / restart / scale</p>
 */
@ExtendWith(MockitoExtension.class)
class DeploymentServiceImplTest {

    @Mock private DeploymentRecordDaoService  deploymentRecordDaoService;
    @Mock private AppTemplateDaoService       appTemplateDaoService;
    @Mock private DeploymentConvert           deploymentConvert;
    @Mock private K8sClientFacade             k8sClientFacade;
    @Mock private K8sResourceGeneratorRegistry generatorRegistry;
    @Mock private ObjectMapper                objectMapper;

    @InjectMocks
    private DeploymentServiceImpl service;

    // ──────────────────────────────────────────────────────────────────────
    // getById
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getById: 记录不存在 → 抛出 404")
    void getById_notFound_throws404() {
        when(deploymentRecordDaoService.getById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.getById(99L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("getById: 记录存在 → 返回详情 VO")
    void getById_found_returnsDetail() {
        DeploymentRecordEntity entity = entity(1L, "inst-a", "platform", "Running");
        DeploymentDetailResponse expected = new DeploymentDetailResponse();
        when(deploymentRecordDaoService.getById(1L)).thenReturn(entity);
        when(deploymentConvert.toDetailResponse(entity)).thenReturn(expected);

        DeploymentDetailResponse result = service.getById(1L);

        assertThat(result).isSameAs(expected);
    }

    // ──────────────────────────────────────────────────────────────────────
    // deploy
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("deploy: 模板不存在 → 抛出 404")
    void deploy_templateNotFound_throws404() {
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(null);

        assertThatThrownBy(() -> service.deploy(deployRequest("inst-1", "ai-service")))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("deploy: 模板已停用 → 抛出 400")
    void deploy_templateInactive_throws400() {
        AppTemplateEntity tpl = template("ai-service", "inactive");
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(tpl);

        assertThatThrownBy(() -> service.deploy(deployRequest("inst-1", "ai-service")))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("deploy: 实例名已存在 → 抛出 409")
    void deploy_instanceNameExists_throws409() {
        AppTemplateEntity tpl = template("ai-service", "active");
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(tpl);
        when(deploymentRecordDaoService.findByInstanceNameAndNamespace("inst-1", "platform"))
                .thenReturn(entity(1L, "inst-1", "platform", "Running"));

        assertThatThrownBy(() -> service.deploy(deployRequest("inst-1", "ai-service")))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(409);
    }

    @Test
    @DisplayName("deploy: 生成器未注册 → 抛出 400")
    void deploy_generatorNotFound_throws400() {
        AppTemplateEntity tpl = template("ai-service", "active");
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(tpl);
        when(deploymentRecordDaoService.findByInstanceNameAndNamespace(any(), any())).thenReturn(null);
        when(generatorRegistry.find("ai-service")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deploy(deployRequest("inst-1", "ai-service")))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("deploy: K8s apply 失败 → DB 记录状态改为 Failed，抛出 500")
    void deploy_k8sApplyFails_setsFailedStatus_throws500() throws Exception {
        AppTemplateEntity tpl = template("ai-service", "active");
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(tpl);
        when(deploymentRecordDaoService.findByInstanceNameAndNamespace(any(), any())).thenReturn(null);

        AbstractK8sResourceGenerator generator = mockGenerator("ai-service");
        when(generator.generate(any(), any(), any())).thenReturn(List.of());
        when(generatorRegistry.find("ai-service")).thenReturn(Optional.of(generator));

        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(k8sClientFacade.serializeResourcesToJson(any())).thenReturn("[]");

        DeploymentRecordEntity saved = entity(5L, "inst-1", "platform", "Deploying");
        when(deploymentRecordDaoService.insert(any())).thenReturn(saved);

        doThrow(new RuntimeException("k8s down")).when(k8sClientFacade).applyResources(any());

        assertThatThrownBy(() -> service.deploy(deployRequest("inst-1", "ai-service")))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(500);

        verify(deploymentRecordDaoService).updateStatus(5L, "Failed");
    }

    @Test
    @DisplayName("deploy: 正常路径 → 资源入库并 apply 到 K8s")
    void deploy_happyPath_savesRecordAndApplies() throws Exception {
        AppTemplateEntity tpl = template("ai-service", "active");
        when(appTemplateDaoService.findByTemplateKey("ai-service")).thenReturn(tpl);
        when(deploymentRecordDaoService.findByInstanceNameAndNamespace(any(), any())).thenReturn(null);

        AbstractK8sResourceGenerator generator = mockGenerator("ai-service");
        when(generator.generate(any(), any(), any())).thenReturn(List.of());
        when(generatorRegistry.find("ai-service")).thenReturn(Optional.of(generator));

        when(objectMapper.writeValueAsString(any())).thenReturn("{}");
        when(k8sClientFacade.serializeResourcesToJson(any())).thenReturn("[]");

        DeploymentRecordEntity saved = entity(10L, "inst-1", "platform", "Deploying");
        when(deploymentRecordDaoService.insert(any())).thenReturn(saved);
        when(deploymentRecordDaoService.getById(10L)).thenReturn(saved);
        when(deploymentConvert.toDetailResponse(saved)).thenReturn(new DeploymentDetailResponse());

        service.deploy(deployRequest("inst-1", "ai-service"));

        verify(deploymentRecordDaoService).insert(any());
        verify(k8sClientFacade).applyResources(any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // delete
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("delete: 记录不存在 → 抛出 404")
    void delete_notFound_throws404() {
        when(deploymentRecordDaoService.getById(99L)).thenReturn(null);

        assertThatThrownBy(() -> service.delete(99L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(404);
    }

    @Test
    @DisplayName("delete: K8s 删除失败 → 状态回滚为 Failed，抛出 500")
    void delete_k8sDeleteFails_rollsBackToFailed_throws500() {
        DeploymentRecordEntity entity = entity(3L, "inst-3", "platform", "Running");
        when(deploymentRecordDaoService.getById(3L)).thenReturn(entity);
        doThrow(new RuntimeException("k8s error"))
                .when(k8sClientFacade).deleteByInstanceName("inst-3", "platform");

        assertThatThrownBy(() -> service.delete(3L))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(500);

        verify(deploymentRecordDaoService).updateStatus(3L, "Deleting");
        verify(deploymentRecordDaoService).updateStatus(3L, "Failed");
    }

    @Test
    @DisplayName("delete: DB 删除失败 → 仅记录警告，不抛异常（K8s 资源已删除）")
    void delete_dbDeleteFails_logsWarningOnly() {
        DeploymentRecordEntity entity = entity(4L, "inst-4", "platform", "Running");
        when(deploymentRecordDaoService.getById(4L)).thenReturn(entity);
        doThrow(new RuntimeException("db error")).when(deploymentRecordDaoService).deleteById(4L);

        // 不应抛出异常
        service.delete(4L);

        verify(k8sClientFacade).deleteByInstanceName("inst-4", "platform");
        verify(deploymentRecordDaoService).deleteById(4L);
    }

    @Test
    @DisplayName("delete: 正常路径 → 标记 Deleting → K8s 删除 → DB 删除")
    void delete_happyPath_fullLifecycle() {
        DeploymentRecordEntity entity = entity(5L, "inst-5", "platform", "Running");
        when(deploymentRecordDaoService.getById(5L)).thenReturn(entity);

        service.delete(5L);

        verify(deploymentRecordDaoService).updateStatus(5L, "Deleting");
        verify(k8sClientFacade).deleteByInstanceName("inst-5", "platform");
        verify(deploymentRecordDaoService).deleteById(5L);
    }

    // ──────────────────────────────────────────────────────────────────────
    // scale
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("scale: 实例处于 Deleting 状态 → 抛出 400")
    void scale_deletingInstance_throws400() {
        DeploymentRecordEntity entity = entity(6L, "inst-6", "platform", "Deleting");
        when(deploymentRecordDaoService.getById(6L)).thenReturn(entity);

        assertThatThrownBy(() -> service.scale(6L, 3))
                .isInstanceOf(HttpMessageException.class)
                .extracting(e -> ((HttpMessageException) e).getHttpStatusCode())
                .isEqualTo(400);
    }

    @Test
    @DisplayName("scale: 正常路径 → 调用 K8s scale 并更新 replicas")
    void scale_happyPath_scalesAndUpdates() {
        DeploymentRecordEntity entity = entity(7L, "inst-7", "platform", "Running");
        entity.setTemplateKey("ai-service");
        when(deploymentRecordDaoService.getById(7L)).thenReturn(entity);

        AbstractK8sResourceGenerator generator = mockGenerator("ai-service");
        when(generator.getWorkloadType())
                .thenReturn(AbstractK8sResourceGenerator.WorkloadType.DEPLOYMENT);
        when(generatorRegistry.find("ai-service")).thenReturn(Optional.of(generator));

        service.scale(7L, 5);

        verify(k8sClientFacade).scaleDeployment("inst-7", "platform", 5);
        verify(deploymentRecordDaoService).updateById(eq(7L), any());
    }

    // ──────────────────────────────────────────────────────────────────────
    // 工具方法
    // ──────────────────────────────────────────────────────────────────────

    private DeploymentCreateRequest deployRequest(String instanceName, String templateKey) {
        DeploymentCreateRequest req = new DeploymentCreateRequest();
        req.setInstanceName(instanceName);
        req.setTemplateKey(templateKey);
        req.setReplicas(1);
        req.setConfig(Map.of());
        return req;
    }

    private AppTemplateEntity template(String key, String status) {
        AppTemplateEntity tpl = new AppTemplateEntity();
        tpl.setId(1L);
        tpl.setTemplateKey(key);
        tpl.setName("模板-" + key);
        tpl.setStatus(status);
        return tpl;
    }

    private DeploymentRecordEntity entity(Long id, String instanceName,
                                           String namespace, String status) {
        DeploymentRecordEntity e = new DeploymentRecordEntity();
        e.setId(id);
        e.setInstanceName(instanceName);
        e.setNamespace(namespace);
        e.setStatus(status);
        e.setTemplateKey("ai-service");
        return e;
    }

    private AbstractK8sResourceGenerator mockGenerator(String templateKey) {
        AbstractK8sResourceGenerator gen = mock(AbstractK8sResourceGenerator.class);
        when(gen.getTemplateKey()).thenReturn(templateKey);
        return gen;
    }
}
