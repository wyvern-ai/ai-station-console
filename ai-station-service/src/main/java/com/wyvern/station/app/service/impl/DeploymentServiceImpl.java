package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.DeploymentFilter;
import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.adapter.vo.response.DeploymentMetaResponse;
import com.wyvern.station.adapter.vo.response.DeploymentResponse;
import com.wyvern.station.adapter.vo.response.EnumOptionResponse;
import com.wyvern.station.adapter.vo.response.K8sEventResponse;
import com.wyvern.station.app.convert.DeploymentConvert;
import com.wyvern.station.app.service.DeploymentService;
import com.wyvern.station.common.enumeration.AppTemplateStatusEnum;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.enumeration.InstanceTypeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.FilterParser;
import com.wyvern.station.common.response.PageResponse;
import com.github.pagehelper.PageInfo;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.common.template.TemplateYamlParser;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator.WorkloadType;
import com.wyvern.station.infrastructure.k8s.generator.K8sResourceGeneratorRegistry;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 功能说明：部署管理服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeploymentServiceImpl implements DeploymentService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final String PASSWORD_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";

    private final DeploymentRecordDaoService deploymentRecordDaoService;
    private final AppTemplateDaoService appTemplateDaoService;
    private final DeploymentConvert deploymentConvert;
    private final K8sClientFacade k8sClientFacade;
    private final K8sResourceGeneratorRegistry generatorRegistry;
    private final ObjectMapper objectMapper;
    private final TemplateYamlParser templateYamlParser;

    @Override
    public DeploymentMetaResponse getMeta() {
        List<EnumOptionResponse> statuses = Arrays.stream(DeploymentStatusEnum.values())
                .map(s -> new EnumOptionResponse(s.getValue(), s.getDisplayName()))
                .collect(Collectors.toList());
        DeploymentMetaResponse meta = new DeploymentMetaResponse();
        meta.setStatuses(statuses);
        return meta;
    }

    @Override
    public DeploymentDetailResponse getById(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        return deploymentConvert.toDetailResponse(entity);
    }

    @Override
    public PageResponse<DeploymentResponse> getPage(int page, int size, String orderBy,
                                                     String orderDirection, DeploymentFilter filter) {
        List<Filter> filters = FilterParser.parseFromObject(filter);
        PageInfo<DeploymentRecordEntity> pageInfo = deploymentRecordDaoService.selectPage(page, size, filters, orderBy, orderDirection);
        return PageResponse.toPageResponseByPageHelper(pageInfo, entities -> entities.stream()
                .map(deploymentConvert::toResponse)
                .collect(Collectors.toList()));
    }

    @Override
    public DeploymentDetailResponse deploy(DeploymentCreateRequest request) {
        String templateKey = request.getTemplateKey();
        String instanceName = request.getInstanceName();
        String namespace = StringUtils.hasText(request.getNamespace()) ? request.getNamespace() : "platform";

        AppTemplateEntity template = appTemplateDaoService.findByTemplateKey(templateKey);
        if (template == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.TEMPLATE_NOT_FOUND);
        }

        if (!AppTemplateStatusEnum.ACTIVE.getCode().equals(template.getStatus())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.TEMPLATE_INACTIVE);
        }

        DeploymentRecordEntity existing = deploymentRecordDaoService
                .findByInstanceNameAndNamespace(instanceName, namespace);
        if (existing != null) {
            throw new HttpMessageException(HttpStatus.CONFLICT, DeploymentExceptionEnum.INSTANCE_NAME_EXISTS);
        }

        AbstractK8sResourceGenerator generator = generatorRegistry.findOrGeneric(templateKey);

        Map<String, Object> config = new HashMap<>(
                request.getConfig() != null ? request.getConfig() : Map.of());
        config.put("instanceName", instanceName);
        config.put("namespace", namespace);
        config.put("replicas", request.getReplicas());
        if (StringUtils.hasText(request.getNodeName())) {
            config.put("nodeName", request.getNodeName());
        }
        // 将模板 YAML 的 metadata 节以 _ 前缀注入 config，供通用生成器读取
        injectMetadata(template.getTemplateYaml(), config);
        // 对未填写的密码类字段自动生成安全随机密码（仅首次部署，applyConfig 不调用此方法）
        fillMissingPasswords(template.getTemplateYaml(), config);

        List<Object> k8sResources;
        if (StringUtils.hasText(request.getManifestYaml())) {
            k8sResources = k8sClientFacade.parseMultiDocumentYaml(request.getManifestYaml().trim(), namespace);
            // 从 manifest 的 Secret 资源中提取密码字段，同步回 config 确保 DB 与 K8s 资源一致
            syncPasswordsFromManifest(k8sResources, config, template.getTemplateYaml());
        } else {
            try {
                k8sResources = generator.generate(instanceName, namespace, config);
            } catch (Exception e) {
                log.error("[Deploy] 生成 K8s 资源失败: {}", e.getMessage(), e);
                throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
            }
        }

        // _manifests 仅运行时使用，不持久化（避免将大段模板文本写入数据库）
        config.remove("_manifests");
        String configJson = serializeToJson(config);
        String resourceJson = k8sClientFacade.serializeResourcesToJson(k8sResources);

        DeploymentRecordEntity entity = new DeploymentRecordEntity();
        entity.setInstanceName(instanceName);
        entity.setNamespace(namespace);
        entity.setTemplateKey(templateKey);
        entity.setTemplateName(template.getName());
        entity.setStatus(DeploymentStatusEnum.PENDING.getValue());
        entity.setInstanceTypeEnum(InstanceTypeEnum.SERVICE.getCode());
        entity.setConfigJson(configJson);
        entity.setResourceJson(resourceJson);
        entity.setReplicas(request.getReplicas());
        entity.setGpuCount(extractIntFromConfig(config, "gpuCount", 0));
        entity.setCpuLimit(extractStringFromConfig(config, "cpuLimit"));
        entity.setMemoryLimit(extractStringFromConfig(config, "memoryLimit"));
        entity.setNodeName(request.getNodeName());
        entity.setRemark(request.getRemark());
        deploymentRecordDaoService.insert(entity);

        try {
            k8sClientFacade.applyResources(k8sResources);
        } catch (Exception e) {
            log.error("[Deploy] K8s apply 失败: {}", e.getMessage(), e);
            deploymentRecordDaoService.updateStatus(entity.getId(), DeploymentStatusEnum.FAILED.getValue());
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
        }

        // insert() 已将自增 id 回填至 entity，无需再次查询数据库
        return deploymentConvert.toDetailResponse(entity);
    }

    @Override
    public void delete(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        // 先标记为 Deleting，防止并发操作；K8s 删除失败时回滚为 Failed
        deploymentRecordDaoService.updateStatus(id, DeploymentStatusEnum.DELETING.getValue());
        String deleteNs = resolveEffectiveNamespace(entity);
        try {
            k8sClientFacade.deleteByInstanceName(entity.getInstanceName(), deleteNs);
        } catch (Exception e) {
            log.error("[Deploy] 删除 K8s 资源失败: {}/{}", deleteNs, entity.getInstanceName(), e);
            deploymentRecordDaoService.updateStatus(id, DeploymentStatusEnum.FAILED.getValue());
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_DELETE_FAILED);
        }
        try {
            deploymentRecordDaoService.deleteById(id);
        } catch (Exception e) {
            // K8s 资源已删除，DB 删除失败只记录警告；StatusSyncScheduler 后续会将其状态同步为 Unknown
            log.warn("[Deploy] K8s 资源已删除但 DB 记录删除失败（id={}），将由状态同步定时任务清理",
                    id, e);
        }
    }

    @Override
    public void restart(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        String status = entity.getStatus();
        if (DeploymentStatusEnum.fromValue(status).isNotOperable()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING);
        }
        WorkloadType type = getWorkloadType(entity);
        String restartNs = resolveEffectiveNamespace(entity);
        switch (type) {
            case DEPLOYMENT -> k8sClientFacade.restartDeployment(entity.getInstanceName(), restartNs);
            case STATEFUL_SET -> k8sClientFacade.restartStatefulSet(entity.getInstanceName(), restartNs);
            default -> throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                    DeploymentExceptionEnum.OPERATION_NOT_SUPPORTED);
        }
    }

    @Override
    public void scale(Long id, int replicas) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        String scaleStatus = entity.getStatus();
        if (DeploymentStatusEnum.fromValue(scaleStatus).isNotOperable()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING);
        }
        WorkloadType type = getWorkloadType(entity);
        String scaleNs = resolveEffectiveNamespace(entity);
        switch (type) {
            case DEPLOYMENT -> k8sClientFacade.scaleDeployment(entity.getInstanceName(), scaleNs, replicas);
            case STATEFUL_SET -> k8sClientFacade.scaleStatefulSet(entity.getInstanceName(), scaleNs, replicas);
            default -> throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                    DeploymentExceptionEnum.OPERATION_NOT_SUPPORTED);
        }
        entity.setReplicas(replicas);
        deploymentRecordDaoService.updateById(id, entity);
    }

    @Override
    public String syncStatus(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        String currentStatus = entity.getStatus();
        // 终态/过渡态：直接返回 DB 中已有状态，无需查询 K8s，保持语义一致
        if (DeploymentStatusEnum.fromValue(currentStatus).isFixed()) {
            return currentStatus;
        }
        String status = resolveStatusFromK8s(entity);
        deploymentRecordDaoService.updateStatus(id, status);
        return status;
    }

    /**
     * 功能说明：根据工作负载类型从 K8s 查询最新运行状态
     *
     * @param entity 部署记录
     * @return K8s 返回的状态字符串
     */
    private String resolveStatusFromK8s(DeploymentRecordEntity entity) {
        String name = entity.getInstanceName();
        String ns = resolveEffectiveNamespace(entity);
        return switch (getWorkloadType(entity)) {
            case JOB -> k8sClientFacade.getJobStatus(name, ns);
            case STATEFUL_SET -> k8sClientFacade.getStatefulSetStatus(name, ns);
            default -> k8sClientFacade.getDeploymentStatusEnum(name, ns);
        };
    }

    /**
     * 功能说明：同步状态时使用的命名空间：表字段优先，空则从 config_json 的 namespace 回退，再默认 platform
     */
    private String resolveEffectiveNamespace(DeploymentRecordEntity entity) {
        if (StringUtils.hasText(entity.getNamespace())) {
            return entity.getNamespace().trim();
        }
        String configJson = entity.getConfigJson();
        if (StringUtils.hasText(configJson)) {
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> map = objectMapper.readValue(configJson, Map.class);
                if (map != null) {
                    Object ns = map.get("namespace");
                    if (ns != null && StringUtils.hasText(ns.toString())) {
                        return ns.toString().trim();
                    }
                }
            } catch (Exception e) {
                log.debug("从 config_json 解析 namespace 失败: {}", e.getMessage());
            }
        }
        return "platform";
    }

    /**
     * 功能说明：解析部署记录的工作负载类型
     *
     * <p>优先从硬编码生成器获取，若为自定义模板则从 configJson 中的 {@code _resourceType} 字段解析。</p>
     *
     * @param entity 部署记录
     * @return 工作负载类型
     */
    private WorkloadType getWorkloadType(DeploymentRecordEntity entity) {
        return generatorRegistry.resolveWorkloadType(entity.getTemplateKey(), entity.getConfigJson());
    }

    /**
     * 功能说明：从模板 YAML 向 config 注入 {@code _resourceType}（持久化）和 {@code _manifests}（运行时）
     *
     * <p>{@code _resourceType} 会随 config 一起持久化到 {@code deployment_record.config_json}，
     * 供 {@link com.wyvern.station.adapter.schedule.StatusSyncScheduler} 查询工作负载类型时使用。</p>
     *
     * <p>{@code _manifests} 为模板的原生 K8s YAML 多文档文本，仅在生成资源前临时注入，
     * 调用方应在序列化 configJson 前将其从 config 中移除（避免将大段 YAML 写入数据库）。</p>
     *
     * @param templateYaml 模板的统一 YAML 字符串，为空时无操作
     * @param config       目标 config Map，将在原地修改
     */
    private void injectMetadata(String templateYaml, Map<String, Object> config) {
        if (!StringUtils.hasText(templateYaml)) {
            return;
        }
        try {
            Map<String, Object> metadata = templateYamlParser.extractMetadata(templateYaml);
            Object resourceType = metadata.get("resourceType");
            if (resourceType != null) {
                config.putIfAbsent("_resourceType", resourceType);
            }
            String manifests = templateYamlParser.extractManifests(templateYaml);
            if (StringUtils.hasText(manifests)) {
                config.put("_manifests", manifests);
            }
        } catch (Exception e) {
            log.warn("[Deploy] 解析模板 YAML 失败，跳过元数据注入: {}", e.getMessage());
        }
    }

    private String serializeToJson(Map<String, Object> obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("[Deployment] 配置快照序列化失败，数据可能不完整", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR,
                    CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    private int extractIntFromConfig(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value == null) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.toString());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    @Override
    public List<K8sEventResponse> listEvents(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        try {
            return k8sClientFacade.listEvents(resolveEffectiveNamespace(entity), entity.getInstanceName());
        } catch (Exception e) {
            log.warn("[Deploy] 获取 K8s 事件失败: id={}", id, e);
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, DeploymentExceptionEnum.K8S_QUERY_FAILED);
        }
    }

    @Override
    public List<String> previewYaml(DeploymentCreateRequest request) {
        String templateKey = request.getTemplateKey();
        String instanceName = request.getInstanceName();
        String namespace = StringUtils.hasText(request.getNamespace()) ? request.getNamespace() : "platform";

        AppTemplateEntity template = appTemplateDaoService.findByTemplateKey(templateKey);
        if (template == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        if (!AppTemplateStatusEnum.ACTIVE.getCode().equals(template.getStatus())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.TEMPLATE_INACTIVE);
        }

        AbstractK8sResourceGenerator generator = generatorRegistry.findOrGeneric(templateKey);

        Map<String, Object> config = new HashMap<>(request.getConfig() != null ? request.getConfig() : Map.of());
        config.put("instanceName", instanceName);
        config.put("namespace", namespace);
        config.put("replicas", request.getReplicas());
        if (StringUtils.hasText(request.getNodeName())) {
            config.put("nodeName", request.getNodeName());
        }
        injectMetadata(template.getTemplateYaml(), config);
        // 预览时同样填充密码，确保预览 YAML 与实际部署一致（用户可在预览中看到/修改密码）
        fillMissingPasswords(template.getTemplateYaml(), config);

        List<Object> k8sResources;
        try {
            k8sResources = generator.generate(instanceName, namespace, config);
        } catch (Exception e) {
            log.error("[Deployment] YAML 预览生成失败: templateKey={}", templateKey, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR,
                    CommonExceptionEnum.INTERNAL_ERROR);
        }
        return k8sClientFacade.serializeResourcesToYaml(k8sResources);
    }

    @Override
    public void applyConfig(Long id, DeploymentCreateRequest request) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        String applyStatus = entity.getStatus();
        if (DeploymentStatusEnum.fromValue(applyStatus).isNotOperable()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING);
        }

        AbstractK8sResourceGenerator generator = generatorRegistry.findOrGeneric(entity.getTemplateKey());

        String namespace = resolveEffectiveNamespace(entity);
        Map<String, Object> newConfig = new HashMap<>(request.getConfig() != null ? request.getConfig() : Map.of());
        newConfig.put("instanceName", entity.getInstanceName());
        newConfig.put("namespace", namespace);
        newConfig.put("replicas", request.getReplicas() > 0 ? request.getReplicas() : entity.getReplicas());
        if (StringUtils.hasText(request.getNodeName())) {
            newConfig.put("nodeName", request.getNodeName());
        }
        // 重新注入模板 YAML 的 metadata 节，确保通用生成器可以读取 _resourceType 等元数据
        AppTemplateEntity applyTemplate = appTemplateDaoService.findByTemplateKey(entity.getTemplateKey());
        if (applyTemplate != null) {
            injectMetadata(applyTemplate.getTemplateYaml(), newConfig);
        }

        List<Object> k8sResources;
        if (StringUtils.hasText(request.getManifestYaml())) {
            k8sResources = k8sClientFacade.parseMultiDocumentYaml(request.getManifestYaml().trim(), namespace);
            if (applyTemplate != null) {
                syncPasswordsFromManifest(k8sResources, newConfig, applyTemplate.getTemplateYaml());
            }
        } else {
            try {
                k8sResources = generator.generate(entity.getInstanceName(), namespace, newConfig);
            } catch (Exception e) {
                log.error("[ApplyConfig] 生成 K8s 资源失败: {}", e.getMessage(), e);
                throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
            }
        }

        // _manifests 仅运行时使用，不持久化
        newConfig.remove("_manifests");
        String newConfigJson = serializeToJson(newConfig);
        String newResourceJson = k8sClientFacade.serializeResourcesToJson(k8sResources);

        try {
            k8sClientFacade.applyResources(k8sResources);
        } catch (Exception e) {
            log.error("[ApplyConfig] K8s apply 失败: {}", e.getMessage(), e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
        }

        entity.setConfigJson(newConfigJson);
        entity.setResourceJson(newResourceJson);
        entity.setReplicas(extractIntFromConfig(newConfig, "replicas", entity.getReplicas()));
        entity.setCpuLimit(extractStringFromConfig(newConfig, "cpuLimit"));
        entity.setMemoryLimit(extractStringFromConfig(newConfig, "memoryLimit"));
        entity.setGpuCount(extractIntFromConfig(newConfig, "gpuCount", entity.getGpuCount() != null ? entity.getGpuCount() : 0));
        // nodeName 无条件写入（允许用户清空节点绑定）
        entity.setNodeName(StringUtils.hasText(request.getNodeName()) ? request.getNodeName() : null);
        // remark 无条件写入（允许用户清空备注）
        entity.setRemark(request.getRemark());
        deploymentRecordDaoService.updateById(id, entity);
        log.info("[ApplyConfig] 配置已更新并应用: id={}, instance={}", id, entity.getInstanceName());
    }

    @Override
    public void applyRawYaml(Long id, String rawYaml) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        if (DeploymentStatusEnum.fromValue(entity.getStatus()).isNotOperable()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.DEPLOYMENT_NOT_RUNNING);
        }
        String namespace = resolveEffectiveNamespace(entity);
        List<Object> k8sResources = k8sClientFacade.parseMultiDocumentYaml(rawYaml, namespace);
        try {
            k8sClientFacade.applyResources(k8sResources);
        } catch (Exception e) {
            log.error("[ApplyRawYaml] K8s apply 失败: {}", e.getMessage(), e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
        }
        entity.setResourceJson(k8sClientFacade.serializeResourcesToJson(k8sResources));
        deploymentRecordDaoService.updateById(id, entity);
        log.info("[ApplyRawYaml] Raw YAML 已应用: id={}, instance={}", id, entity.getInstanceName());
    }

    private String extractStringFromConfig(Map<String, Object> config, String key) {
        Object value = config.get(key);
        return value != null ? value.toString() : null;
    }

    /**
     * 功能说明：对 config 中未填写的密码类字段自动生成安全随机密码
     *
     * <p>从模板 schema.properties 中扫描名称含 "password"（忽略大小写）的字段，
     * 若 config 中对应值为空或缺失，则填入一个 16 位随机字母数字密码。</p>
     *
     * @param templateYaml 模板 YAML 字符串
     * @param config       部署配置 Map，会就地修改
     */
    private void fillMissingPasswords(String templateYaml, Map<String, Object> config) {
        Set<String> passwordKeys = templateYamlParser.extractPasswordFieldKeys(templateYaml);
        for (String key : passwordKeys) {
            Object existing = config.get(key);
            if (existing == null || existing.toString().isBlank()) {
                String generated = generateSecurePassword(16);
                config.put(key, generated);
                log.info("[Deploy] 字段 '{}' 未填写，已自动生成随机密码", key);
            }
        }
    }

    /**
     * 功能说明：使用 SecureRandom 生成指定长度的随机字母数字密码
     *
     * <p>字符集仅含大小写字母和数字，确保密码在 JDBC URL、YAML 等场景中无需转义。</p>
     *
     * @param length 密码长度
     * @return 随机密码字符串
     */
    private String generateSecurePassword(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(PASSWORD_CHARS.charAt(SECURE_RANDOM.nextInt(PASSWORD_CHARS.length())));
        }
        return sb.toString();
    }

    /**
     * 功能说明：从已解析的 K8s 资源列表中提取 Secret.stringData 的密码字段，同步回 config
     *
     * <p>当使用用户自定义的 manifestYaml 部署时，资源由前端 YAML 直接解析，
     * 密码由前端预览步骤生成并嵌入 YAML，此方法确保 DB 中存储的 config 与 K8s Secret 保持一致。</p>
     *
     * @param k8sResources 已解析的 K8s 资源列表
     * @param config       部署配置 Map，会就地修改
     * @param templateYaml 模板 YAML 字符串，用于确定哪些字段是密码字段
     */
    private void syncPasswordsFromManifest(List<Object> k8sResources, Map<String, Object> config, String templateYaml) {
        Set<String> passwordKeys = templateYamlParser.extractPasswordFieldKeys(templateYaml);
        if (passwordKeys.isEmpty()) return;
        for (Object resource : k8sResources) {
            if (resource instanceof io.fabric8.kubernetes.api.model.Secret secret) {
                Map<String, String> stringData = secret.getStringData();
                if (stringData == null) continue;
                for (String key : passwordKeys) {
                    String value = stringData.get(key);
                    if (value != null && !value.isBlank()) {
                        config.put(key, value);
                        log.debug("[Deploy] 从 manifest Secret 同步字段 '{}' 到 config", key);
                    }
                }
            }
        }
    }
}
