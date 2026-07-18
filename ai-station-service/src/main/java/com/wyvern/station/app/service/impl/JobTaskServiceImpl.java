package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.JobTaskRunRequest;
import com.wyvern.station.adapter.vo.response.JobExecutionResponse;
import com.wyvern.station.adapter.vo.response.JobTaskDetailResponse;
import com.wyvern.station.adapter.vo.response.JobTaskResponse;
import com.wyvern.station.app.convert.JobTaskConvert;
import com.wyvern.station.app.service.JobTaskService;
import com.wyvern.station.common.enumeration.AppTemplateStatusEnum;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.enumeration.InstanceTypeEnum;
import com.wyvern.station.common.enumeration.JobExecutionStatusEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.common.template.TemplateYamlParser;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.dao.JobExecutionRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator;
import com.wyvern.station.infrastructure.k8s.generator.K8sResourceGeneratorRegistry;
import io.fabric8.kubernetes.api.model.batch.v1.CronJob;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 功能说明：Job 任务管理服务实现
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class JobTaskServiceImpl implements JobTaskService {

    /**
     * 触发接口路径模板（RESTful 子资源风格），供详情页展示给接入方。
     * 占位符 %s 为 Job 任务的数据库 id，格式化后得到 POST /api/v1/job-tasks/{id}/executions。
     */
    private static final String TRIGGER_API_TEMPLATE = "/api/v1/job-tasks/%s/executions";

    /**
     * k3s Job 名称最大长度，受 Kubernetes DNS label 规范限制（最多 63 字符）。
     */
    private static final int MAX_JOB_NAME_LENGTH = 63;

    /**
     * 唯一后缀的总字符数，含连字符："-xxxxxxxx" 共 9 个字符。
     * 与 {@link #MAX_JOB_NAME_LENGTH} 共同决定前缀截断长度。
     */
    private static final int SUFFIX_LENGTH = 9;

    private final DeploymentRecordDaoService    deploymentRecordDaoService;
    private final JobExecutionRecordDaoService  jobExecutionRecordDaoService;
    private final AppTemplateDaoService         appTemplateDaoService;
    private final K8sClientFacade               k8sClientFacade;
    private final K8sResourceGeneratorRegistry  generatorRegistry;
    private final ObjectMapper                  objectMapper;
    private final TemplateYamlParser            templateYamlParser;
    private final JobTaskConvert                jobTaskConvert;

    // ──────────────────────────────────────────────────────────────
    // 发布
    // ──────────────────────────────────────────────────────────────

    @Override
    public JobTaskDetailResponse publish(DeploymentCreateRequest request) {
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

        // 仅保存配置，不提交 k3s
        Map<String, Object> config = new HashMap<>(request.getConfig() != null ? request.getConfig() : Map.of());
        config.put("instanceName", instanceName);
        config.put("namespace", namespace);
        // 注入 _resourceType 到 configJson，供后续触发时生成 Job 使用
        injectResourceType(template.getTemplateYaml(), config);
        // 用户在预览中微调后的多文档 YAML，触发执行时优先按此清单应用（每次执行 Job 名会加唯一后缀）
        if (StringUtils.hasText(request.getManifestYaml())) {
            config.put("_publishedManifestYaml", request.getManifestYaml().trim());
        }
        // _manifests 不持久化
        config.remove("_manifests");

        String configJson = serializeToJson(config);

        DeploymentRecordEntity entity = new DeploymentRecordEntity();
        entity.setInstanceName(instanceName);
        entity.setNamespace(namespace);
        entity.setTemplateKey(templateKey);
        entity.setTemplateName(template.getName());
        entity.setStatus(DeploymentStatusEnum.REGISTERED.getValue());
        entity.setInstanceTypeEnum(InstanceTypeEnum.JOB_TASK.getCode());
        entity.setConfigJson(configJson);
        entity.setNodeName(request.getNodeName());
        entity.setRemark(request.getRemark());
        // Job 任务无副本概念，GPU/CPU/内存按需保留
        entity.setReplicas(1);
        entity.setGpuCount(extractIntFromConfig(config, "gpuCount", 0));
        entity.setCpuLimit(extractStringFromConfig(config, "cpuLimit"));
        entity.setMemoryLimit(extractStringFromConfig(config, "memoryLimit"));

        deploymentRecordDaoService.insert(entity);
        log.info("[JobTask] 发布任务成功: instanceName={}, namespace={}", instanceName, namespace);

        return toDetailResponse(entity, List.of());
    }

    // ──────────────────────────────────────────────────────────────
    // 触发执行
    // ──────────────────────────────────────────────────────────────

    @Override
    public JobExecutionResponse run(Long id, JobTaskRunRequest request) {
        DeploymentRecordEntity taskEntity = deploymentRecordDaoService.getById(id);

        if (taskEntity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        if (!InstanceTypeEnum.JOB_TASK.getCode().equals(taskEntity.getInstanceTypeEnum())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.OPERATION_NOT_SUPPORTED);
        }

        String instanceName = taskEntity.getInstanceName();
        String namespace = taskEntity.getNamespace();
        String jobName = buildUniqueJobName(instanceName);

        // 从存储的 configJson 恢复配置
        Map<String, Object> config = deserializeConfig(taskEntity.getConfigJson());

        Object publishedYamlObj = config.remove("_publishedManifestYaml");
        String publishedYaml = publishedYamlObj != null ? publishedYamlObj.toString() : null;
        if (!StringUtils.hasText(publishedYaml)) {
            publishedYaml = null;
        }

        // 叠加业务输入参数（仅覆盖 input 中传入的 key，基础设施参数来自 configJson 不受影响）
        if (request != null && request.getInput() != null) {
            config.putAll(request.getInput());
        }

        AbstractK8sResourceGenerator generator = generatorRegistry.findOrGeneric(taskEntity.getTemplateKey());
        List<Object> k8sResources;
        try {
            if (publishedYaml != null) {
                k8sResources = new ArrayList<>(k8sClientFacade.parseMultiDocumentYaml(publishedYaml, namespace));
                applyUniqueNameToBatchWorkloadResources(k8sResources, jobName);
            } else {
                // 重新注入 _manifests（发布时已移除，触发时需从模板重新加载）
                AppTemplateEntity template = appTemplateDaoService.findByTemplateKey(taskEntity.getTemplateKey());
                if (template != null && StringUtils.hasText(template.getTemplateYaml())) {
                    String manifests = templateYamlParser.extractManifests(template.getTemplateYaml());
                    if (StringUtils.hasText(manifests)) {
                        config.put("_manifests", manifests);
                    }
                }
                config.put("instanceName", jobName);
                config.put("namespace", namespace);
                k8sResources = generator.generate(jobName, namespace, config);
            }
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[JobTask] 生成 k3s 资源失败: instanceName={}, jobName={}", instanceName, jobName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
        }

        // 创建执行记录（记录本次业务输入参数快照）
        String paramsJson = request != null && request.getInput() != null
                ? serializeToJson(request.getInput()) : null;

        JobExecutionRecordEntity execution = new JobExecutionRecordEntity();
        execution.setJobTaskId(taskEntity.getId());
        execution.setInstanceName(instanceName);
        execution.setJobName(jobName);
        execution.setNamespace(namespace);
        execution.setStatus(JobExecutionStatusEnum.RUNNING.getValue());
        execution.setParamsJson(paramsJson);
        execution.setStartedAt(new Date());
        jobExecutionRecordDaoService.insert(execution);

        // 提交 k3s
        try {
            k8sClientFacade.applyResources(k8sResources);
            log.info("[JobTask] 触发 Job 执行: instanceName={}, jobName={}, execId={}",
                    instanceName, jobName, execution.getId());
        } catch (Exception e) {
            log.error("[JobTask] k3s apply 失败: jobName={}", jobName, e);
            jobExecutionRecordDaoService.updateStatus(execution.getId(), JobExecutionStatusEnum.FAILED.getValue());
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, DeploymentExceptionEnum.K8S_APPLY_FAILED);
        }

        return jobTaskConvert.toExecutionResponse(execution);
    }

    // ──────────────────────────────────────────────────────────────
    // 查询
    // ──────────────────────────────────────────────────────────────

    @Override
    public PageResponse<JobTaskResponse> getPage(int page, int size, String instanceNameLike) {
        PageHelper.startPage(page, size);
        List<DeploymentRecordEntity> records = deploymentRecordDaoService.findJobTaskPage(instanceNameLike);
        PageInfo<DeploymentRecordEntity> pageInfo = new PageInfo<>(records);
        return PageResponse.toPageResponseByPageHelper(pageInfo,
                entities -> entities.stream().map(this::toJobTaskResponse).collect(Collectors.toList()));
    }

    @Override
    public JobTaskDetailResponse getById(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null || !InstanceTypeEnum.JOB_TASK.getCode().equals(entity.getInstanceTypeEnum())) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        List<JobExecutionRecordEntity> executions = jobExecutionRecordDaoService.findByJobTaskId(id);
        // 详情只返回最近 10 条
        List<JobExecutionRecordEntity> recent = executions.size() > 10 ? executions.subList(0, 10) : executions;
        return toDetailResponse(entity, recent);
    }

    @Override
    public List<JobExecutionResponse> listExecutions(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null || !InstanceTypeEnum.JOB_TASK.getCode().equals(entity.getInstanceTypeEnum())) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        return jobExecutionRecordDaoService.findByJobTaskId(id).stream()
                .map(jobTaskConvert::toExecutionResponse)
                .collect(Collectors.toList());
    }

    @Override
    public String syncExecutionStatus(Long executionId) {
        JobExecutionRecordEntity execution = jobExecutionRecordDaoService.getById(executionId);
        if (execution == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        JobExecutionStatusEnum current = JobExecutionStatusEnum.fromValue(execution.getStatus());
        if (!current.isActive()) {
            return execution.getStatus();
        }
        String newStatus = k8sClientFacade.getJobStatus(execution.getJobName(), execution.getNamespace());
        if (!newStatus.equals(execution.getStatus())) {
            if (JobExecutionStatusEnum.COMPLETED.getValue().equals(newStatus)
                    || JobExecutionStatusEnum.FAILED.getValue().equals(newStatus)) {
                JobExecutionRecordEntity update = new JobExecutionRecordEntity();
                update.setStatus(newStatus);
                update.setCompletedAt(new Date());
                jobExecutionRecordDaoService.updateById(executionId, update);
            } else {
                jobExecutionRecordDaoService.updateStatus(executionId, newStatus);
            }
        }
        return newStatus;
    }

    @Override
    public void delete(Long id) {
        DeploymentRecordEntity entity = deploymentRecordDaoService.getById(id);
        if (entity == null || !InstanceTypeEnum.JOB_TASK.getCode().equals(entity.getInstanceTypeEnum())) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, DeploymentExceptionEnum.DEPLOYMENT_NOT_FOUND);
        }
        deploymentRecordDaoService.deleteById(id);
        log.info("[JobTask] 删除任务定义: id={}, instanceName={}", id, entity.getInstanceName());
    }

    // ──────────────────────────────────────────────────────────────
    // 私有辅助方法
    // ──────────────────────────────────────────────────────────────

    /**
     * 生成唯一 Job 名称，格式：{instanceName截断}-{8位UUID}，总长度不超过 63 字符
     */
    private String buildUniqueJobName(String instanceName) {
        String suffix = "-" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        int maxBase = MAX_JOB_NAME_LENGTH - SUFFIX_LENGTH;
        String base = instanceName.length() > maxBase ? instanceName.substring(0, maxBase) : instanceName;
        return base + suffix;
    }

    /**
     * 将清单中的 Job / CronJob 元数据名称改为本次执行的唯一名，避免多次触发冲突。
     */
    private void applyUniqueNameToBatchWorkloadResources(List<Object> resources, String executionJobName) {
        for (Object o : resources) {
            if (o instanceof Job job && job.getMetadata() != null) {
                job.getMetadata().setName(executionJobName);
            } else if (o instanceof CronJob cronJob && cronJob.getMetadata() != null) {
                cronJob.getMetadata().setName(executionJobName);
            }
        }
    }

    private void injectResourceType(String templateYaml, Map<String, Object> config) {
        if (!StringUtils.hasText(templateYaml)) {
            return;
        }
        try {
            Map<String, Object> metadata = templateYamlParser.extractMetadata(templateYaml);
            Object resourceType = metadata.get("resourceType");
            if (resourceType != null) {
                config.putIfAbsent("_resourceType", resourceType);
            }
        } catch (Exception e) {
            log.warn("[JobTask] 解析模板 YAML metadata 失败: {}", e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> deserializeConfig(String configJson) {
        try {
            return objectMapper.readValue(configJson, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            log.error("[JobTask] 反序列化 configJson 失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    private String serializeToJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.error("[JobTask] 序列化失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    private int extractIntFromConfig(Map<String, Object> config, String key, int defaultValue) {
        Object value = config.get(key);
        if (value == null) return defaultValue;
        try { return Integer.parseInt(value.toString()); } catch (NumberFormatException e) { return defaultValue; }
    }

    private String extractStringFromConfig(Map<String, Object> config, String key) {
        Object value = config.get(key);
        return value != null ? value.toString() : null;
    }

    private JobTaskResponse toJobTaskResponse(DeploymentRecordEntity entity) {
        JobTaskResponse resp = jobTaskConvert.toListResponse(entity);
        // 补充执行统计（不在 entity 中，需额外查询）
        List<JobExecutionRecordEntity> executions = jobExecutionRecordDaoService.findByJobTaskId(entity.getId());
        resp.setExecutionCount(executions.size());
        if (!executions.isEmpty()) {
            JobExecutionRecordEntity last = executions.get(0);
            resp.setLastExecutionStatus(last.getStatus());
            resp.setLastExecutionStatusDisplayName(JobExecutionStatusEnum.displayNameOf(last.getStatus()));
            resp.setLastExecutionTime(last.getCreatedAt());
        }
        return resp;
    }

    private JobTaskDetailResponse toDetailResponse(DeploymentRecordEntity entity,
                                                    List<JobExecutionRecordEntity> recentExecutions) {
        JobTaskDetailResponse resp = jobTaskConvert.toDetailResponse(entity);
        resp.setTriggerApiPath(String.format(TRIGGER_API_TEMPLATE, entity.getId()));
        // 从模板提取 paramSchema，供调用方知道触发接口 input 可传哪些 key
        try {
            AppTemplateEntity template = appTemplateDaoService.findByTemplateKey(entity.getTemplateKey());
            if (template != null && StringUtils.hasText(template.getTemplateYaml())) {
                resp.setParamSchema(templateYamlParser.extractSchemaJson(template.getTemplateYaml()));
            }
        } catch (Exception e) {
            log.warn("[JobTask] 提取 paramSchema 失败: templateKey={}, err={}",
                    entity.getTemplateKey(), e.getMessage());
        }
        resp.setRecentExecutions(recentExecutions.stream()
                .map(jobTaskConvert::toExecutionResponse)
                .collect(Collectors.toList()));
        return resp;
    }
}
