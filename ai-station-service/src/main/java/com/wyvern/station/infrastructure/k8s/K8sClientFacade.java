package com.wyvern.station.infrastructure.k8s;

import com.wyvern.station.adapter.vo.response.K8sEventResponse;
import com.wyvern.station.adapter.vo.response.WorkloadResponse;
import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator.WorkloadType;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import io.fabric8.kubernetes.api.model.ConfigMap;
import io.fabric8.kubernetes.api.model.ConfigMapBuilder;
import io.fabric8.kubernetes.api.model.Event;
import io.fabric8.kubernetes.api.model.HasMetadata;
import io.fabric8.kubernetes.api.model.ObjectMeta;
import io.fabric8.kubernetes.api.model.Namespace;
import io.fabric8.kubernetes.api.model.NamespaceBuilder;
import io.fabric8.kubernetes.api.model.PersistentVolumeClaim;
import io.fabric8.kubernetes.api.model.Pod;
import io.fabric8.kubernetes.api.model.Secret;
import io.fabric8.kubernetes.api.model.Service;
import io.fabric8.kubernetes.api.model.ServicePort;
import io.fabric8.kubernetes.api.model.networking.v1.Ingress;
import io.fabric8.kubernetes.api.model.networking.v1.IngressRule;
import io.fabric8.kubernetes.api.model.networking.v1.HTTPIngressPath;
import io.fabric8.kubernetes.api.model.storage.StorageClass;
import io.fabric8.kubernetes.api.model.apps.DaemonSet;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.ReplicaSet;
import io.fabric8.kubernetes.api.model.apps.StatefulSet;
import io.fabric8.kubernetes.api.model.batch.v1.CronJob;
import io.fabric8.kubernetes.api.model.batch.v1.Job;
import io.fabric8.kubernetes.api.model.batch.v1.JobStatus;
import io.fabric8.kubernetes.api.model.PersistentVolume;
import io.fabric8.kubernetes.api.model.Endpoints;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.LogWatch;
import io.fabric8.kubernetes.client.utils.Serialization;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 功能说明：Kubernetes 客户端门面，封装常用 K8s 操作
 * <p>业务层通过此类与 Fabric8 交互，不直接依赖 KubernetesClient</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class K8sClientFacade {

    private final K8sClientHolder clientHolder;
    private final ObjectMapper objectMapper;

    /**
     * 功能说明：获取当前 KubernetesClient，K3s 未连接时抛出 503
     */
    private KubernetesClient k8s() {
        return clientHolder.getClient();
    }

    /**
     * 功能说明：K3s 是否已连接
     *
     * <p>供定时任务、调度器在离线模式下跳过依赖集群的逻辑，避免反复抛 {@link HttpMessageException}。</p>
     *
     * @return 已建立有效客户端时为 {@code true}
     */
    public boolean isConnected() {
        return clientHolder.isConnected();
    }

    /**
     * 功能说明：应用（create or update）K8s 资源列表
     *
     * @param resources K8s 资源对象列表（Fabric8 对象）
     */
    public void applyResources(List<Object> resources) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        KubernetesClient k8sClient = k8s();
        for (Object resource : resources) {
            if (resource instanceof HasMetadata hasMetadata) {
                k8sClient.resource(hasMetadata).forceConflicts().serverSideApply();
                String resName = hasMetadata.getMetadata() != null ? hasMetadata.getMetadata().getName() : "<unknown>";
                log.info("[K8s] Apply 资源: {}/{}", hasMetadata.getKind(), resName);
            }
        }
    }

    /**
     * 功能说明：将多文档 YAML（以 {@code ---} 分隔）解析为 Fabric8 {@link HasMetadata} 对象列表。
     *
     * <p>与 {@link com.wyvern.station.infrastructure.k8s.generator.GenericK8sResourceGenerator} 中
     * manifest 切分规则一致；某文档解析失败或无任何有效资源时抛出 {@link HttpMessageException}。</p>
     *
     * @param multiDocYaml     完整 YAML 文本
     * @param defaultNamespace 资源未写 {@code metadata.namespace} 时的默认值
     * @return 可交给 {@link #applyResources(List)} 的对象列表
     */
    public List<Object> parseMultiDocumentYaml(String multiDocYaml, String defaultNamespace) {
        if (multiDocYaml == null || multiDocYaml.isBlank()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.MANIFEST_YAML_INVALID,
                    "YAML 内容为空");
        }
        List<Object> resources = new ArrayList<>();
        String[] docs = multiDocYaml.split("(?m)^---\\s*$");
        for (String doc : docs) {
            String trimmed = doc.strip();
            if (trimmed.isEmpty()) {
                continue;
            }
            try {
                byte[] bytes = trimmed.getBytes(StandardCharsets.UTF_8);
                Object parsed = Serialization.unmarshal(new ByteArrayInputStream(bytes));
                if (parsed instanceof HasMetadata resource) {
                    if (resource.getMetadata() != null
                            && !StringUtils.hasText(resource.getMetadata().getNamespace())) {
                        resource.getMetadata().setNamespace(defaultNamespace);
                    }
                    resources.add(resource);
                }
            } catch (HttpMessageException e) {
                throw e;
            } catch (Exception e) {
                log.warn("[K8s] YAML 文档解析失败: {}", e.getMessage());
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.MANIFEST_YAML_INVALID,
                        e.getMessage() != null ? e.getMessage() : "解析异常");
            }
        }
        if (resources.isEmpty()) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, DeploymentExceptionEnum.MANIFEST_YAML_INVALID,
                    "未解析到任何 K8s 资源（需为可识别的 apiVersion/kind）");
        }
        return resources;
    }

    /**
     * 功能说明：删除指定命名空间下以实例名为 app label 的所有资源
     *
     * @param instanceName 实例名称
     * @param namespace    命名空间
     */
    public void deleteByInstanceName(String instanceName, String namespace) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        KubernetesClient k8sClient = k8s();
        // 命名空间级资源统一用 instance 标签匹配（兼容 controller/gateway/console 等子组件）
        Map<String, String> instanceLabels = Map.of("managed-by", "ai-station", "instance", instanceName);
        try {
            k8sClient.apps().deployments().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.apps().statefulSets().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.batch().v1().jobs().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.services().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.secrets().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.configMaps().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.persistentVolumeClaims().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.network().v1().ingresses().inNamespace(namespace).withLabels(instanceLabels).delete();
            k8sClient.serviceAccounts().inNamespace(namespace).withLabels(instanceLabels).delete();
            // 集群级资源（ClusterRole、ClusterRoleBinding、IngressClass）同样使用 instance 标签
            k8sClient.rbac().clusterRoles().withLabels(instanceLabels).delete();
            k8sClient.rbac().clusterRoleBindings().withLabels(instanceLabels).delete();
            k8sClient.network().v1().ingressClasses().withLabels(instanceLabels).delete();
            // 注意：不删除命名空间本身，避免 Terminating 状态导致重新部署冲突
            log.info("[K8s] 删除实例资源: {}/{}", namespace, instanceName);
        } catch (Exception e) {
            log.error("[K8s] 删除实例资源失败: {}/{}", namespace, instanceName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：获取 Deployment 当前状态
     *
     * @param name      Deployment 名称
     * @param namespace 命名空间
     * @return 状态字符串（Running/Pending/Failed/Unknown）
     */
    public String getDeploymentStatusEnum(String name, String namespace) {
        if (!clientHolder.isConnected()) {
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
        try {
            Deployment dep = k8s().apps().deployments().inNamespace(namespace).withName(name).get();
            if (dep == null) {
                return DeploymentStatusEnum.UNKNOWN.getValue();
            }
            Integer desired = dep.getSpec() != null ? dep.getSpec().getReplicas() : null;
            Integer ready = dep.getStatus() != null && dep.getStatus().getReadyReplicas() != null
                    ? dep.getStatus().getReadyReplicas() : 0;
            if (desired != null && desired.equals(ready)) {
                return DeploymentStatusEnum.RUNNING.getValue();
            }
            return DeploymentStatusEnum.PENDING.getValue();
        } catch (Exception e) {
            log.warn("[K8s] 获取 Deployment 状态失败: {}/{}", namespace, name, e);
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
    }

    /**
     * 功能说明：获取 StatefulSet 当前状态
     *
     * @param name      StatefulSet 名称
     * @param namespace 命名空间
     * @return 状态字符串
     */
    public String getStatefulSetStatus(String name, String namespace) {
        if (!clientHolder.isConnected()) {
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
        try {
            StatefulSet ss = k8s().apps().statefulSets().inNamespace(namespace).withName(name).get();
            if (ss == null) {
                log.warn("[K8s] StatefulSet 不存在或无法读取: namespace={}, name={}", namespace, name);
                return DeploymentStatusEnum.UNKNOWN.getValue();
            }
            Integer desired = ss.getSpec() != null ? ss.getSpec().getReplicas() : null;
            Integer ready = ss.getStatus() != null && ss.getStatus().getReadyReplicas() != null
                    ? ss.getStatus().getReadyReplicas() : 0;
            if (desired != null && desired.equals(ready)) {
                return DeploymentStatusEnum.RUNNING.getValue();
            }
            return DeploymentStatusEnum.PENDING.getValue();
        } catch (Exception e) {
            log.warn("[K8s] 获取 StatefulSet 状态失败: {}/{}", namespace, name, e);
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
    }

    /**
     * 功能说明：获取 Job 当前状态
     *
     * @param name      Job 名称
     * @param namespace 命名空间
     * @return 状态字符串
     */
    public String getJobStatus(String name, String namespace) {
        if (!clientHolder.isConnected()) {
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
        try {
            Job job = k8s().batch().v1().jobs().inNamespace(namespace).withName(name).get();
            if (job == null) {
                return DeploymentStatusEnum.UNKNOWN.getValue();
            }
            JobStatus status = job.getStatus();
            if (status == null) {
                return DeploymentStatusEnum.PENDING.getValue();
            }
            if (status.getSucceeded() != null && status.getSucceeded() > 0) {
                return DeploymentStatusEnum.COMPLETED.getValue();
            }
            if (status.getFailed() != null && status.getFailed() > 0) {
                return DeploymentStatusEnum.FAILED.getValue();
            }
            if (status.getActive() != null && status.getActive() > 0) {
                return DeploymentStatusEnum.RUNNING.getValue();
            }
            return DeploymentStatusEnum.PENDING.getValue();
        } catch (Exception e) {
            log.warn("[K8s] 获取 Job 状态失败: {}/{}", namespace, name, e);
            return DeploymentStatusEnum.UNKNOWN.getValue();
        }
    }

    /**
     * 功能说明：列出指定命名空间下匹配 label 的 Pod 列表
     *
     * @param namespace   命名空间
     * @param labelKey    标签键
     * @param labelValue  标签值
     * @return Pod 列表
     */
    public List<Pod> listPods(String namespace, String labelKey, String labelValue) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        return k8s().pods().inNamespace(namespace)
                .withLabel(labelKey, labelValue)
                .list().getItems();
    }

    /**
     * 功能说明：重启 Deployment（等价于 kubectl rollout restart，patch restartedAt 注解触发滚动重启）
     *
     * @param name      Deployment 名称
     * @param namespace 命名空间
     */
    public void restartDeployment(String name, String namespace) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        String now = Instant.now().toString();
        k8s().apps().deployments().inNamespace(namespace).withName(name)
                .edit(d -> {
                    var meta = d.getSpec().getTemplate().getMetadata();
                    if (meta == null) {
                        meta = new ObjectMeta();
                        d.getSpec().getTemplate().setMetadata(meta);
                    }
                    if (meta.getAnnotations() == null) {
                        meta.setAnnotations(new HashMap<>());
                    }
                    meta.getAnnotations().put("kubectl.kubernetes.io/restartedAt", now);
                    return d;
                });
        log.info("[K8s] 触发 Deployment 重启: {}/{}", namespace, name);
    }

    /**
     * 功能说明：调整 Deployment 副本数
     *
     * @param name      Deployment 名称
     * @param namespace 命名空间
     * @param replicas  目标副本数
     */
    public void scaleDeployment(String name, String namespace, int replicas) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        k8s().apps().deployments().inNamespace(namespace).withName(name)
                .scale(replicas);
        log.info("[K8s] 调整 Deployment 副本数: {}/{} -> {}", namespace, name, replicas);
    }

    /**
     * 功能说明：重启 StatefulSet（等价于 kubectl rollout restart，patch restartedAt 注解触发滚动重启）
     *
     * @param name      StatefulSet 名称
     * @param namespace 命名空间
     */
    public void restartStatefulSet(String name, String namespace) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        String now = Instant.now().toString();
        k8s().apps().statefulSets().inNamespace(namespace).withName(name)
                .edit(ss -> {
                    var meta = ss.getSpec().getTemplate().getMetadata();
                    if (meta == null) {
                        meta = new ObjectMeta();
                        ss.getSpec().getTemplate().setMetadata(meta);
                    }
                    if (meta.getAnnotations() == null) {
                        meta.setAnnotations(new HashMap<>());
                    }
                    meta.getAnnotations().put("kubectl.kubernetes.io/restartedAt", now);
                    return ss;
                });
        log.info("[K8s] 触发 StatefulSet 重启: {}/{}", namespace, name);
    }

    /**
     * 功能说明：调整 StatefulSet 副本数
     *
     * @param name      StatefulSet 名称
     * @param namespace 命名空间
     * @param replicas  目标副本数
     */
    public void scaleStatefulSet(String name, String namespace, int replicas) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        k8s().apps().statefulSets().inNamespace(namespace).withName(name)
                .scale(replicas);
        log.info("[K8s] 调整 StatefulSet 副本数: {}/{} -> {}", namespace, name, replicas);
    }

    /**
     * 功能说明：将资源对象序列化为 JSON 字符串（用于存储快照）
     *
     * @param resources 资源列表
     * @return JSON 字符串
     */
    public String serializeResourcesToJson(List<Object> resources) {
        try {
            return objectMapper.writeValueAsString(resources);
        } catch (Exception e) {
            log.error("[K8s] 序列化 K8s 资源列表失败，共 {} 个资源", resources.size(), e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：查找指定命名空间中当前或最近发生过 OOMKilled 的 Pod 名称列表
     * <p>同时检查容器当前状态（state.terminated）和上一次终止状态（lastState.terminated）</p>
     *
     * @param namespace 命名空间
     * @return OOMKilled Pod 名称列表
     */
    public List<String> findOomKilledPodNames(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        List<Pod> pods = k8s().pods().inNamespace(namespace).list().getItems();
        for (Pod pod : pods) {
            if (pod.getMetadata() == null || pod.getMetadata().getName() == null) {
                continue;
            }
            if (pod.getStatus() == null || pod.getStatus().getContainerStatuses() == null) {
                continue;
            }
            boolean oomKilled = pod.getStatus().getContainerStatuses().stream()
                    .anyMatch(cs -> isOomKilled(cs.getState()) || isOomKilled(cs.getLastState()));
            if (oomKilled) {
                result.add(pod.getMetadata().getName());
            }
        }
        return result;
    }

    /**
     * 功能说明：查找指定命名空间中存在失败记录且尚未成功的 Job 名称列表
     *
     * @param namespace 命名空间
     * @return 失败 Job 名称列表
     */
    public List<String> findFailedJobNames(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        List<String> result = new ArrayList<>();
        List<Job> jobs = k8s().batch().v1().jobs().inNamespace(namespace).list().getItems();
        for (Job job : jobs) {
            if (job.getMetadata() == null || job.getMetadata().getName() == null) {
                continue;
            }
            if (job.getStatus() == null) {
                continue;
            }
            Integer failed = job.getStatus().getFailed();
            Integer succeeded = job.getStatus().getSucceeded();
            if (failed != null && failed > 0 && (succeeded == null || succeeded == 0)) {
                result.add(job.getMetadata().getName());
            }
        }
        return result;
    }

    /**
     * 功能说明：检查 K8s 中对应 workload 资源是否存在
     *
     * <p>与状态查询方法（{@code getDeploymentStatusEnum} 等）的关键区别：
     * 此方法<strong>不吞异常</strong>——若因 K8s API 异常（网络不通、ApiServer 重启等）导致
     * 无法访问，会直接抛出异常，让调用方感知到"API 暂时不可用"，
     * 而不是误判为"资源不存在"。</p>
     *
     * @param instanceName 实例名称（Deployment/StatefulSet/Job 的名称）
     * @param namespace    命名空间
     * @param type         工作负载类型
     * @return {@code true} 表示资源确实存在；{@code false} 表示资源确认不存在
     * @throws Exception K8s API 异常（需与"资源不存在"区分）
     */
    public boolean resourceExists(String instanceName, String namespace, WorkloadType type) throws Exception {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        KubernetesClient k8sClient = k8s();
        return switch (type) {
            case STATEFUL_SET ->
                    k8sClient.apps().statefulSets().inNamespace(namespace).withName(instanceName).get() != null;
            case JOB ->
                    k8sClient.batch().v1().jobs().inNamespace(namespace).withName(instanceName).get() != null;
            default ->
                    k8sClient.apps().deployments().inNamespace(namespace).withName(instanceName).get() != null;
        };
    }

    /**
     * 功能说明：查询指定命名空间下与某实例相关的 K8s 事件列表
     *
     * @param namespace    命名空间
     * @param instanceName 实例名称（involvedObject.name），为 null 时返回全部事件
     * @return 事件列表（按最后发生时间降序）
     */
    public List<K8sEventResponse> listEvents(String namespace, String instanceName) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        KubernetesClient k8sClient = k8s();
        try {
            List<Event> events;
            if (instanceName != null) {
                // 拉取命名空间下所有事件后在内存过滤，原因：
                //   fieldSelector 只支持精确匹配，无法覆盖 Pod（gitlab-0）、
                //   Service（gitlab-web）等以 instanceName 为前缀的关联对象。
                events = k8sClient.v1().events().inNamespace(namespace).list().getItems()
                        .stream()
                        .filter(e -> {
                            if (e.getInvolvedObject() == null) return false;
                            String name = e.getInvolvedObject().getName();
                            if (name == null) return false;
                            return name.equals(instanceName) || name.startsWith(instanceName + "-");
                        })
                        .collect(java.util.stream.Collectors.toList());
            } else {
                events = k8sClient.v1().events().inNamespace(namespace).list().getItems();
            }
            return events.stream()
                    .sorted(Comparator.comparing(
                            (Event e) -> parseEventTimestamp(e),
                            Comparator.reverseOrder()))
                    .map(e -> {
                        K8sEventResponse vo = new K8sEventResponse();
                        vo.setType(e.getType() != null ? e.getType() : "Normal");
                        vo.setReason(e.getReason() != null ? e.getReason() : "");
                        vo.setMessage(e.getMessage() != null ? e.getMessage() : "");
                        vo.setInvolvedObjectName(
                                e.getInvolvedObject() != null ? e.getInvolvedObject().getName() : "");
                        vo.setInvolvedObjectKind(
                                e.getInvolvedObject() != null ? e.getInvolvedObject().getKind() : "");
                        vo.setLastTimestamp(e.getLastTimestamp() != null ? e.getLastTimestamp() : "");
                        vo.setCount(e.getCount() != null ? e.getCount() : 1);
                        return vo;
                    })
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取事件列表失败: {}/{}", namespace, instanceName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：将 K8s 资源对象列表序列化为 YAML 字符串列表（每个资源一个 YAML 文档）
     *
     * @param resources K8s 资源列表
     * @return 每个资源对应的 YAML 字符串列表
     */
    public List<String> serializeResourcesToYaml(List<Object> resources) {
        int[] failCount = {0};
        List<String> result = resources.stream()
                .map(r -> {
                    try {
                        if (r instanceof HasMetadata hm) {
                            String rawYaml = Serialization.asYaml(hm);
                            return stripLeadingYamlDocumentSeparator(normalizeYamlBlockIndent(rawYaml));
                        }
                        return objectMapper.writeValueAsString(r);
                    } catch (Exception ex) {
                        failCount[0]++;
                        log.warn("[K8s] 序列化资源为 YAML 失败，该项将被跳过: {}", ex.getMessage());
                        return "";
                    }
                })
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
        if (failCount[0] > 0) {
            log.warn("[K8s] YAML 序列化共 {} 项资源，其中 {} 项失败已跳过，实际输出 {} 项",
                    resources.size(), failCount[0], result.size());
        }
        return result;
    }

    /**
     * 功能说明：将 Fabric8 {@link Serialization#asYaml} 输出用 SnakeYAML 重新排版。
     *
     * <p>默认 asYaml 对 {@code volumeClaimTemplates} 等「键下列表」常把 {@code -} 与父键顶格对齐，
     * 与仓库内手写模板及 kubectl 习惯不一致；解析后再按块样式、2 空格缩进与序列指示符缩进输出。</p>
     *
     * @param raw Fabric8 生成的单文档 YAML
     * @return 排版后的 YAML；失败时原样返回
     */
    private String normalizeYamlBlockIndent(String raw) {
        if (raw == null || raw.isBlank()) {
            return raw;
        }
        try {
            LoaderOptions loaderOptions = new LoaderOptions();
            Yaml parser = new Yaml(new SafeConstructor(loaderOptions));
            Object data = parser.load(raw);
            if (data == null) {
                return raw;
            }
            DumperOptions dumpOptions = new DumperOptions();
            dumpOptions.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
            dumpOptions.setIndent(2);
            // 使「映射键下的块序列」中 - 相对键多缩进一层（否则 ports:\n- item 与 kubectl 习惯不一致）
            dumpOptions.setIndicatorIndent(2);
            dumpOptions.setIndentWithIndicator(true);
            dumpOptions.setPrettyFlow(true);
            Yaml dumper = new Yaml(dumpOptions);
            String out = dumper.dump(data);
            return out.endsWith("\n") ? out : out + "\n";
        } catch (Exception e) {
            log.debug("[K8s] YAML 缩进规范化失败，保留 Fabric8 原始输出: {}", e.getMessage());
            return raw;
        }
    }

    /**
     * 去掉文档开头的 {@code ---}，避免前端用 {@code \\n---\\n} 拼接多段时出现 {@code ---\\n---}。
     */
    private static String stripLeadingYamlDocumentSeparator(String yaml) {
        if (yaml == null || yaml.isEmpty()) {
            return yaml;
        }
        String s = yaml.stripLeading();
        while (s.startsWith("---")) {
            s = s.substring(3).stripLeading();
            if (s.startsWith("\r\n")) {
                s = s.substring(2).stripLeading();
            } else if (s.startsWith("\n")) {
                s = s.substring(1).stripLeading();
            }
        }
        return s.isEmpty() ? yaml : (s.endsWith("\n") ? s : s + "\n");
    }

    /**
     * 将 K8s Event 的 lastTimestamp 解析为 {@link Instant}，用于精确的时间排序。
     * 优先使用 {@code lastTimestamp}，不可用时回退到 {@code EPOCH}，保证排序稳定性。
     */
    private Instant parseEventTimestamp(Event event) {
        String ts = event.getLastTimestamp();
        if (ts != null && !ts.isEmpty()) {
            try {
                return Instant.parse(ts);
            } catch (DateTimeParseException ignored) {
                log.debug("[K8s] 无法解析 Event 时间戳: {}", ts);
            }
        }
        // lastTimestamp 不可用时使用 creationTimestamp（metadata）
        if (event.getMetadata() != null && event.getMetadata().getCreationTimestamp() != null) {
            try {
                return Instant.parse(event.getMetadata().getCreationTimestamp());
            } catch (DateTimeParseException ignored) {
            }
        }
        return Instant.EPOCH;
    }

    /**
     * 功能说明：列出指定命名空间（或全部命名空间）下的所有工作负载（Deployment / StatefulSet / Job）
     *
     * <p>直接从 K8s API 实时查询，不依赖本系统数据库。K3s 未连接时返回空列表。</p>
     *
     * @param namespace 命名空间，为 {@code null} 或空字符串时查询所有命名空间
     * @return 工作负载列表，按创建时间倒序
     */
    public List<WorkloadResponse> listWorkloads(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        KubernetesClient k8sClient = k8s();
        boolean allNs = namespace == null || namespace.isBlank();
        List<WorkloadResponse> result = new ArrayList<>();

        try {
            // Deployments
            List<io.fabric8.kubernetes.api.model.apps.Deployment> deployments = allNs
                    ? k8sClient.apps().deployments().inAnyNamespace().list().getItems()
                    : k8sClient.apps().deployments().inNamespace(namespace).list().getItems();
            for (io.fabric8.kubernetes.api.model.apps.Deployment dep : deployments) {
                WorkloadResponse r = new WorkloadResponse();
                r.setName(dep.getMetadata().getName());
                r.setKind("Deployment");
                r.setNamespace(dep.getMetadata().getNamespace());
                r.setCreationTime(dep.getMetadata().getCreationTimestamp());
                r.setManagedByStation(isManagedByStation(dep.getMetadata().getLabels()));
                Integer desired = dep.getSpec() != null ? dep.getSpec().getReplicas() : 1;
                Integer ready = dep.getStatus() != null && dep.getStatus().getReadyReplicas() != null
                        ? dep.getStatus().getReadyReplicas() : 0;
                r.setDesiredReplicas(desired);
                r.setReadyReplicas(ready);
                r.setStatus(resolveReplicaStatus(desired, ready));
                r.setImages(extractImages(dep.getSpec() != null ? dep.getSpec().getTemplate() : null));
                result.add(r);
            }

            // StatefulSets
            List<io.fabric8.kubernetes.api.model.apps.StatefulSet> statefulSets = allNs
                    ? k8sClient.apps().statefulSets().inAnyNamespace().list().getItems()
                    : k8sClient.apps().statefulSets().inNamespace(namespace).list().getItems();
            for (io.fabric8.kubernetes.api.model.apps.StatefulSet ss : statefulSets) {
                WorkloadResponse r = new WorkloadResponse();
                r.setName(ss.getMetadata().getName());
                r.setKind("StatefulSet");
                r.setNamespace(ss.getMetadata().getNamespace());
                r.setCreationTime(ss.getMetadata().getCreationTimestamp());
                r.setManagedByStation(isManagedByStation(ss.getMetadata().getLabels()));
                Integer desired = ss.getSpec() != null ? ss.getSpec().getReplicas() : 1;
                Integer ready = ss.getStatus() != null && ss.getStatus().getReadyReplicas() != null
                        ? ss.getStatus().getReadyReplicas() : 0;
                r.setDesiredReplicas(desired);
                r.setReadyReplicas(ready);
                r.setStatus(resolveReplicaStatus(desired, ready));
                r.setImages(extractImages(ss.getSpec() != null ? ss.getSpec().getTemplate() : null));
                result.add(r);
            }

            // Jobs
            List<io.fabric8.kubernetes.api.model.batch.v1.Job> jobs = allNs
                    ? k8sClient.batch().v1().jobs().inAnyNamespace().list().getItems()
                    : k8sClient.batch().v1().jobs().inNamespace(namespace).list().getItems();
            for (io.fabric8.kubernetes.api.model.batch.v1.Job job : jobs) {
                WorkloadResponse r = new WorkloadResponse();
                r.setName(job.getMetadata().getName());
                r.setKind("Job");
                r.setNamespace(job.getMetadata().getNamespace());
                r.setCreationTime(job.getMetadata().getCreationTimestamp());
                r.setManagedByStation(isManagedByStation(job.getMetadata().getLabels()));
                Integer completions = job.getSpec() != null ? job.getSpec().getCompletions() : 1;
                io.fabric8.kubernetes.api.model.batch.v1.JobStatus js = job.getStatus();
                Integer succeeded = js != null && js.getSucceeded() != null ? js.getSucceeded() : 0;
                r.setDesiredReplicas(completions != null ? completions : 1);
                r.setReadyReplicas(succeeded);
                r.setStatus(resolveJobStatus(js));
                r.setImages(extractImages(job.getSpec() != null ? job.getSpec().getTemplate() : null));
                result.add(r);
            }
        } catch (Exception e) {
            log.warn("[K8s] 查询工作负载列表失败: {}", e.getMessage());
        }

        result.sort(Comparator.comparing(
                w -> w.getCreationTime() != null ? w.getCreationTime() : "",
                Comparator.reverseOrder()));
        return result;
    }

    /**
     * 功能说明：列出指定工作负载（Deployment / StatefulSet / Job）下的 Pod 简要信息
     *
     * <p>Deployment / StatefulSet 通过 spec.selector.matchLabels 匹配；
     * Job 通过内置标签 {@code job-name=&lt;name&gt;} 匹配。</p>
     *
     * @param namespace    命名空间
     * @param kind         工作负载类型：Deployment / StatefulSet / Job
     * @param workloadName 工作负载名称
     * @return Pod 简要信息列表，每项含 name、phase、containers（容器名列表）
     */
    public List<Map<String, Object>> listPodsForWorkload(String namespace, String kind, String workloadName) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        KubernetesClient k8sClient = k8s();
        List<Pod> pods;
        try {
            pods = switch (kind) {
                case "Job" -> k8sClient.pods().inNamespace(namespace)
                        .withLabel("job-name", workloadName).list().getItems();
                case "StatefulSet" -> {
                    var ss = k8sClient.apps().statefulSets().inNamespace(namespace).withName(workloadName).get();
                    if (ss == null || ss.getSpec() == null || ss.getSpec().getSelector() == null) {
                        yield List.of();
                    }
                    yield k8sClient.pods().inNamespace(namespace)
                            .withLabels(ss.getSpec().getSelector().getMatchLabels()).list().getItems();
                }
                default -> {   // Deployment
                    var dep = k8sClient.apps().deployments().inNamespace(namespace).withName(workloadName).get();
                    if (dep == null || dep.getSpec() == null || dep.getSpec().getSelector() == null) {
                        yield List.of();
                    }
                    yield k8sClient.pods().inNamespace(namespace)
                            .withLabels(dep.getSpec().getSelector().getMatchLabels()).list().getItems();
                }
            };
        } catch (Exception e) {
            log.warn("[K8s] 查询工作负载 Pod 列表失败: {}/{}/{}", namespace, kind, workloadName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
        return pods.stream().map(pod -> {
            Map<String, Object> map = new HashMap<>();
            map.put("name", pod.getMetadata().getName());
            map.put("phase", pod.getStatus() != null && pod.getStatus().getPhase() != null
                    ? pod.getStatus().getPhase() : "Unknown");
            List<String> containers = pod.getSpec() != null && pod.getSpec().getContainers() != null
                    ? pod.getSpec().getContainers().stream()
                            .map(io.fabric8.kubernetes.api.model.Container::getName)
                            .collect(Collectors.toList())
                    : List.of();
            map.put("containers", containers);
            return map;
        }).collect(Collectors.toList());
    }

    /**
     * 功能说明：打开 Pod 日志流（先回放历史行，再持续跟踪新日志）
     *
     * <p>调用方负责在流结束或连接断开时调用 {@link LogWatch#close()} 释放资源。</p>
     *
     * @param namespace     命名空间
     * @param podName       Pod 名称
     * @param containerName 容器名称（为 null 或空时取第一个容器）
     * @param tailLines     历史回放行数（≤ 0 时默认 300）
     * @return Fabric8 LogWatch，调用方持有并负责关闭
     */
    public LogWatch openLogWatch(String namespace, String podName, String containerName, int tailLines) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        int lines = tailLines > 0 ? tailLines : 300;
        try {
            var podOp = k8s().pods().inNamespace(namespace).withName(podName);
            if (containerName != null && !containerName.isBlank()) {
                return podOp.inContainer(containerName).tailingLines(lines).watchLog();
            }
            return podOp.tailingLines(lines).watchLog();
        } catch (Exception e) {
            log.warn("[K8s] 打开日志流失败: {}/{}/{}", namespace, podName, containerName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：获取指定 Pod 容器的最近日志文本
     *
     * @param namespace     命名空间
     * @param podName       Pod 名称
     * @param containerName 容器名称（为 null 时取 Pod 内第一个容器）
     * @param tailLines     返回的最大行数（≤ 0 时默认 200）
     * @return 日志文本字符串
     */
    public String getPodLogs(String namespace, String podName, String containerName, int tailLines) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        int lines = tailLines > 0 ? tailLines : 200;
        try {
            var logOp = k8s().pods().inNamespace(namespace).withName(podName);
            String log = containerName != null && !containerName.isBlank()
                    ? logOp.inContainer(containerName).tailingLines(lines).getLog()
                    : logOp.tailingLines(lines).getLog();
            return log != null ? log : "";
        } catch (Exception e) {
            log.warn("[K8s] 获取 Pod 日志失败: {}/{}/{}", namespace, podName, containerName, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出集群中所有命名空间
     *
     * @return 命名空间名称列表（按名称排序）
     */
    public List<Namespace> listNamespaces() {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            return k8s().namespaces().list().getItems().stream()
                    .sorted(Comparator.comparing(ns -> ns.getMetadata().getName()))
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取命名空间列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：创建命名空间（若已存在则忽略）
     *
     * @param name 命名空间名称，须符合 RFC 1123 DNS Label 规范
     */
    public void createNamespace(String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            Namespace existing = k8s().namespaces().withName(name).get();
            if (existing != null) {
                log.info("[K8s] 命名空间已存在，跳过创建: {}", name);
                return;
            }
            Namespace ns = new NamespaceBuilder()
                    .withNewMetadata()
                        .withName(name)
                        .addToLabels("managed-by", "ai-station")
                    .endMetadata()
                    .build();
            k8s().namespaces().resource(ns).create();
            log.info("[K8s] 创建命名空间成功: {}", name);
        } catch (Exception e) {
            log.error("[K8s] 创建命名空间失败: {}", name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：更新命名空间标签（全量替换）
     *
     * @param name   命名空间名称
     * @param labels 新标签集合（null 表示清空所有标签）
     */
    public void updateNamespaceLabels(String name, Map<String, String> labels) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            Namespace ns = k8s().namespaces().withName(name).get();
            if (ns == null) {
                throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
            }
            k8s().namespaces().withName(name).edit(n ->
                new NamespaceBuilder(n)
                    .editMetadata()
                        .withLabels(labels != null ? labels : Map.of())
                    .endMetadata()
                    .build()
            );
            log.info("[K8s] 更新命名空间标签: {}, labels={}", name, labels);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 更新命名空间标签失败: {}", name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除命名空间
     *
     * <p>系统保留命名空间（default / kube-system / kube-public / kube-node-lease）禁止删除。</p>
     *
     * @param name 命名空间名称
     */
    public void deleteNamespace(String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        List<String> reserved = List.of("default", "kube-system", "kube-public", "kube-node-lease");
        if (reserved.contains(name)) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST);
        }
        try {
            k8s().namespaces().withName(name).delete();
            log.info("[K8s] 删除命名空间成功: {}", name);
        } catch (Exception e) {
            log.error("[K8s] 删除命名空间失败: {}", name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 集群资源只读查询（PVC / Service / Event / ConfigMap）
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：列出 PersistentVolumeClaim 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return PVC 信息列表，含 name、namespace、storageClass、capacity、phase 等字段
     */
    public List<Map<String, Object>> listPVCs(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<PersistentVolumeClaim> items = allNs
                    ? k8s().persistentVolumeClaims().inAnyNamespace().list().getItems()
                    : k8s().persistentVolumeClaims().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(p -> p.getMetadata().getNamespace() + "/" + p.getMetadata().getName()))
                    .map(pvc -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", pvc.getMetadata().getName());
                        m.put("namespace", pvc.getMetadata().getNamespace());
                        var spec = pvc.getSpec();
                        m.put("storageClass", spec != null ? spec.getStorageClassName() : "");
                        m.put("accessModes", spec != null && spec.getAccessModes() != null
                                ? String.join(",", spec.getAccessModes()) : "");
                        var status = pvc.getStatus();
                        m.put("phase", status != null ? status.getPhase() : "Unknown");
                        m.put("capacity", status != null && status.getCapacity() != null
                                ? status.getCapacity().getOrDefault("storage", new io.fabric8.kubernetes.api.model.Quantity()).toString()
                                : "");
                        m.put("volumeName", spec != null ? spec.getVolumeName() : "");
                        m.put("createdAt", pvc.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 PVC 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 Service 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Service 信息列表，含 name、namespace、type、clusterIP、externalIP、ports 等字段
     */
    public List<Map<String, Object>> listServices(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Service> items = allNs
                    ? k8s().services().inAnyNamespace().list().getItems()
                    : k8s().services().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(s -> s.getMetadata().getNamespace() + "/" + s.getMetadata().getName()))
                    .map(svc -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", svc.getMetadata().getName());
                        m.put("namespace", svc.getMetadata().getNamespace());
                        var spec = svc.getSpec();
                        m.put("type", spec != null ? spec.getType() : "");
                        m.put("clusterIP", spec != null ? spec.getClusterIP() : "");
                        // 外部 IP（LoadBalancer）
                        String externalIP = "";
                        if (svc.getStatus() != null && svc.getStatus().getLoadBalancer() != null) {
                            var ingresses = svc.getStatus().getLoadBalancer().getIngress();
                            if (ingresses != null && !ingresses.isEmpty()) {
                                var ing = ingresses.get(0);
                                externalIP = ing.getIp() != null ? ing.getIp() : ing.getHostname();
                            }
                        }
                        m.put("externalIP", externalIP);
                        // 端口列表
                        List<String> ports = List.of();
                        if (spec != null && spec.getPorts() != null) {
                            ports = spec.getPorts().stream()
                                    .map(p -> formatServicePort(p))
                                    .collect(Collectors.toList());
                        }
                        m.put("ports", ports);
                        m.put("createdAt", svc.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Service 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    private String formatServicePort(ServicePort p) {
        String proto = p.getProtocol() != null ? p.getProtocol() : "TCP";
        String target = p.getTargetPort() != null ? p.getTargetPort().toString() : "";
        if (p.getNodePort() != null && p.getNodePort() > 0) {
            return proto + ":" + p.getPort() + "→" + target + " (NodePort:" + p.getNodePort() + ")";
        }
        return proto + ":" + p.getPort() + "→" + target;
    }

    /**
     * 功能说明：列出集群 Events
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @param type      事件类型过滤：Warning / Normal，为空时不过滤
     * @return Event 信息列表（最多 500 条），按最后发生时间倒序，含 namespace、type、reason、message 等字段
     */
    public List<Map<String, Object>> listClusterEvents(String namespace, String type) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Event> items = allNs
                    ? k8s().v1().events().inAnyNamespace().list().getItems()
                    : k8s().v1().events().inNamespace(namespace).list().getItems();
            return items.stream()
                    .filter(e -> type == null || type.isBlank() || type.equalsIgnoreCase(e.getType()))
                    .sorted(Comparator.comparing((Event e) -> {
                        String t = e.getLastTimestamp() != null ? e.getLastTimestamp()
                                : (e.getMetadata().getCreationTimestamp() != null ? e.getMetadata().getCreationTimestamp() : "");
                        return t;
                    }).reversed())
                    .limit(500)
                    .map(ev -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("namespace", ev.getMetadata().getNamespace());
                        m.put("type", ev.getType());
                        m.put("reason", ev.getReason());
                        m.put("message", ev.getMessage());
                        var obj = ev.getInvolvedObject();
                        m.put("objectKind", obj != null ? obj.getKind() : "");
                        m.put("objectName", obj != null ? obj.getName() : "");
                        m.put("count", ev.getCount() != null ? ev.getCount() : 1);
                        m.put("lastTime", ev.getLastTimestamp() != null ? ev.getLastTimestamp()
                                : ev.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Events 失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 ConfigMap 列表（只返回元数据，不返回 data 内容）
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return ConfigMap 信息列表，含 name、namespace、keyCount、keys（key 名列表）、createdAt 字段
     */
    public List<Map<String, Object>> listConfigMaps(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<ConfigMap> items = allNs
                    ? k8s().configMaps().inAnyNamespace().list().getItems()
                    : k8s().configMaps().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(c -> c.getMetadata().getNamespace() + "/" + c.getMetadata().getName()))
                    .map(cm -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", cm.getMetadata().getName());
                        m.put("namespace", cm.getMetadata().getNamespace());
                        int keyCount = cm.getData() != null ? cm.getData().size() : 0;
                        m.put("keyCount", keyCount);
                        m.put("keys", cm.getData() != null ? new java.util.ArrayList<>(cm.getData().keySet()) : List.of());
                        m.put("data", cm.getData() != null ? cm.getData() : Map.of());
                        m.put("createdAt", cm.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 ConfigMap 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 Secret 列表（只返回元数据和 key 名，不返回 value 内容）
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Secret 信息列表，含 name、namespace、type、keyCount、keys、createdAt
     */
    public List<Map<String, Object>> listSecrets(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Secret> items = allNs
                    ? k8s().secrets().inAnyNamespace().list().getItems()
                    : k8s().secrets().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(s -> s.getMetadata().getNamespace() + "/" + s.getMetadata().getName()))
                    .map(secret -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", secret.getMetadata().getName());
                        m.put("namespace", secret.getMetadata().getNamespace());
                        m.put("type", secret.getType() != null ? secret.getType() : "Opaque");
                        int keyCount = secret.getData() != null ? secret.getData().size() : 0;
                        m.put("keyCount", keyCount);
                        m.put("keys", secret.getData() != null ? new java.util.ArrayList<>(secret.getData().keySet()) : List.of());
                        m.put("createdAt", secret.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Secret 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：获取单个 ConfigMap 的完整数据（含 data 键值对，供查看/编辑使用）
     *
     * @param namespace 命名空间
     * @param name      ConfigMap 名称
     * @return ConfigMap 完整数据 Map，含 name、namespace、data（键值 Map）、createdAt
     */
    public Map<String, Object> getConfigMapData(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            ConfigMap cm = k8s().configMaps().inNamespace(namespace).withName(name).get();
            if (cm == null) {
                throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
            }
            Map<String, Object> m = new java.util.LinkedHashMap<>();
            m.put("name", cm.getMetadata().getName());
            m.put("namespace", cm.getMetadata().getNamespace());
            m.put("data", cm.getData() != null ? cm.getData() : Map.of());
            m.put("createdAt", cm.getMetadata().getCreationTimestamp());
            return m;
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[K8s] 获取 ConfigMap 详情失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：更新 ConfigMap 的 data（全量替换）
     *
     * @param namespace 命名空间
     * @param name      ConfigMap 名称
     * @param data      新 data 键值对（全量替换，传入空 Map 则清空）
     */
    public void updateConfigMap(String namespace, String name, Map<String, String> data) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            ConfigMap existing = k8s().configMaps().inNamespace(namespace).withName(name).get();
            if (existing == null) {
                throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
            }
            k8s().configMaps().inNamespace(namespace).withName(name).edit(cm ->
                new ConfigMapBuilder(cm)
                    .withData(data != null ? data : Map.of())
                    .build()
            );
            log.info("[K8s] 更新 ConfigMap: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 更新 ConfigMap 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 Ingress 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Ingress 信息列表，含 name、namespace、ingressClass、rules（host/path/service）、createdAt
     */
    public List<Map<String, Object>> listIngresses(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Ingress> items = allNs
                    ? k8s().network().v1().ingresses().inAnyNamespace().list().getItems()
                    : k8s().network().v1().ingresses().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(i -> i.getMetadata().getNamespace() + "/" + i.getMetadata().getName()))
                    .map(ingress -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", ingress.getMetadata().getName());
                        m.put("namespace", ingress.getMetadata().getNamespace());
                        String ingressClass = ingress.getSpec() != null
                                ? ingress.getSpec().getIngressClassName() : null;
                        m.put("ingressClass", ingressClass != null ? ingressClass : "-");
                        List<String> rules = new java.util.ArrayList<>();
                        if (ingress.getSpec() != null && ingress.getSpec().getRules() != null) {
                            for (IngressRule rule : ingress.getSpec().getRules()) {
                                String host = rule.getHost() != null ? rule.getHost() : "*";
                                if (rule.getHttp() != null && rule.getHttp().getPaths() != null) {
                                    for (HTTPIngressPath path : rule.getHttp().getPaths()) {
                                        String svc = path.getBackend() != null
                                                && path.getBackend().getService() != null
                                                ? path.getBackend().getService().getName() : "?";
                                        int port = path.getBackend() != null
                                                && path.getBackend().getService() != null
                                                && path.getBackend().getService().getPort() != null
                                                ? path.getBackend().getService().getPort().getNumber() : 0;
                                        rules.add(host + path.getPath() + " → " + svc + ":" + port);
                                    }
                                } else {
                                    rules.add(host);
                                }
                            }
                        }
                        m.put("rules", rules);
                        m.put("createdAt", ingress.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Ingress 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 StorageClass 列表（集群级资源，无命名空间）
     *
     * @return StorageClass 信息列表，含 name、provisioner、reclaimPolicy、volumeBindingMode、isDefault、createdAt
     */
    public List<Map<String, Object>> listStorageClasses() {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            List<StorageClass> items = k8s().storage().v1().storageClasses().list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(s -> s.getMetadata().getName()))
                    .map(sc -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", sc.getMetadata().getName());
                        m.put("provisioner", sc.getProvisioner() != null ? sc.getProvisioner() : "-");
                        m.put("reclaimPolicy", sc.getReclaimPolicy() != null ? sc.getReclaimPolicy() : "-");
                        m.put("volumeBindingMode", sc.getVolumeBindingMode() != null ? sc.getVolumeBindingMode() : "-");
                        Map<String, String> annotations = sc.getMetadata().getAnnotations();
                        boolean isDefault = annotations != null
                                && "true".equals(annotations.get("storageclass.kubernetes.io/is-default-class"));
                        m.put("isDefault", isDefault);
                        m.put("createdAt", sc.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 StorageClass 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    // ──────────────────────────────────────────────────────────────────────────
    // 扩展资源：Pod / DaemonSet / ReplicaSet / CronJob / PV / Endpoints / YAML
    // ──────────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：列出 Pod 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Pod 信息列表，含 name、namespace、nodeName、phase、ready、restarts、containers、createdAt
     */
    public List<Map<String, Object>> listPods(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Pod> items = allNs
                    ? k8s().pods().inAnyNamespace().list().getItems()
                    : k8s().pods().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(p -> p.getMetadata().getNamespace() + "/" + p.getMetadata().getName()))
                    .map(pod -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", pod.getMetadata().getName());
                        m.put("namespace", pod.getMetadata().getNamespace());
                        m.put("nodeName", pod.getSpec() != null ? pod.getSpec().getNodeName() : "-");
                        String phase = pod.getStatus() != null && pod.getStatus().getPhase() != null
                                ? pod.getStatus().getPhase() : "Unknown";
                        m.put("phase", phase);
                        int totalContainers = pod.getSpec() != null && pod.getSpec().getContainers() != null
                                ? pod.getSpec().getContainers().size() : 0;
                        int readyContainers = 0;
                        int totalRestarts = 0;
                        if (pod.getStatus() != null && pod.getStatus().getContainerStatuses() != null) {
                            for (var cs : pod.getStatus().getContainerStatuses()) {
                                if (Boolean.TRUE.equals(cs.getReady())) readyContainers++;
                                if (cs.getRestartCount() != null) totalRestarts += cs.getRestartCount();
                            }
                        }
                        m.put("ready", readyContainers + "/" + totalContainers);
                        m.put("restarts", totalRestarts);
                        List<String> containers = pod.getSpec() != null && pod.getSpec().getContainers() != null
                                ? pod.getSpec().getContainers().stream().map(c -> c.getName()).collect(Collectors.toList())
                                : List.of();
                        m.put("containers", containers);
                        m.put("createdAt", pod.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Pod 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 Pod（用于强制重启）
     *
     * @param namespace 命名空间
     * @param name      Pod 名称
     */
    public void deletePod(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().pods().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 Pod: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 Pod 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 Deployment
     *
     * @param namespace 命名空间
     * @param name      Deployment 名称
     */
    public void deleteDeployment(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().apps().deployments().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 Deployment: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 Deployment 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 StatefulSet
     *
     * @param namespace 命名空间
     * @param name      StatefulSet 名称
     */
    public void deleteStatefulSet(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().apps().statefulSets().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 StatefulSet: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 StatefulSet 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 DaemonSet
     *
     * @param namespace 命名空间
     * @param name      DaemonSet 名称
     */
    public void deleteDaemonSet(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().apps().daemonSets().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 DaemonSet: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 DaemonSet 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 ReplicaSet
     *
     * @param namespace 命名空间
     * @param name      ReplicaSet 名称
     */
    public void deleteReplicaSet(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().apps().replicaSets().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 ReplicaSet: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 ReplicaSet 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 Job
     *
     * @param namespace 命名空间
     * @param name      Job 名称
     */
    public void deleteJob(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().batch().v1().jobs().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 Job: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 Job 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：删除指定 CronJob
     *
     * @param namespace 命名空间
     * @param name      CronJob 名称
     */
    public void deleteCronJob(String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            k8s().batch().v1().cronjobs().inNamespace(namespace).withName(name).delete();
            log.info("[K8s] 删除 CronJob: {}/{}", namespace, name);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.error("[K8s] 删除 CronJob 失败: {}/{}", namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 DaemonSet 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return DaemonSet 信息列表
     */
    public List<Map<String, Object>> listDaemonSets(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<DaemonSet> items = allNs
                    ? k8s().apps().daemonSets().inAnyNamespace().list().getItems()
                    : k8s().apps().daemonSets().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(d -> d.getMetadata().getNamespace() + "/" + d.getMetadata().getName()))
                    .map(ds -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", ds.getMetadata().getName());
                        m.put("namespace", ds.getMetadata().getNamespace());
                        int desired = ds.getStatus() != null && ds.getStatus().getDesiredNumberScheduled() != null
                                ? ds.getStatus().getDesiredNumberScheduled() : 0;
                        int ready = ds.getStatus() != null && ds.getStatus().getNumberReady() != null
                                ? ds.getStatus().getNumberReady() : 0;
                        m.put("desired", desired);
                        m.put("ready", ready);
                        m.put("status", ready >= desired && desired > 0 ? "Running" : "Pending");
                        m.put("images", extractImages(ds.getSpec() != null ? ds.getSpec().getTemplate() : null));
                        m.put("createdAt", ds.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 DaemonSet 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 ReplicaSet 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return ReplicaSet 信息列表，含所属 Deployment 名称
     */
    public List<Map<String, Object>> listReplicaSets(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<ReplicaSet> items = allNs
                    ? k8s().apps().replicaSets().inAnyNamespace().list().getItems()
                    : k8s().apps().replicaSets().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(r -> r.getMetadata().getNamespace() + "/" + r.getMetadata().getName()))
                    .map(rs -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", rs.getMetadata().getName());
                        m.put("namespace", rs.getMetadata().getNamespace());
                        int desired = rs.getSpec() != null && rs.getSpec().getReplicas() != null
                                ? rs.getSpec().getReplicas() : 0;
                        int ready = rs.getStatus() != null && rs.getStatus().getReadyReplicas() != null
                                ? rs.getStatus().getReadyReplicas() : 0;
                        m.put("desired", desired);
                        m.put("ready", ready);
                        String owner = rs.getMetadata().getOwnerReferences() != null
                                ? rs.getMetadata().getOwnerReferences().stream()
                                    .filter(or -> "Deployment".equals(or.getKind()))
                                    .map(or -> or.getName()).findFirst().orElse("-")
                                : "-";
                        m.put("owner", owner);
                        m.put("images", extractImages(rs.getSpec() != null ? rs.getSpec().getTemplate() : null));
                        m.put("createdAt", rs.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 ReplicaSet 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 CronJob 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return CronJob 信息列表，含 schedule、lastRun、active 等字段
     */
    public List<Map<String, Object>> listCronJobs(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<CronJob> items = allNs
                    ? k8s().batch().v1().cronjobs().inAnyNamespace().list().getItems()
                    : k8s().batch().v1().cronjobs().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(c -> c.getMetadata().getNamespace() + "/" + c.getMetadata().getName()))
                    .map(cj -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", cj.getMetadata().getName());
                        m.put("namespace", cj.getMetadata().getNamespace());
                        m.put("schedule", cj.getSpec() != null ? cj.getSpec().getSchedule() : "-");
                        m.put("suspend", cj.getSpec() != null && Boolean.TRUE.equals(cj.getSpec().getSuspend()));
                        m.put("active", cj.getStatus() != null && cj.getStatus().getActive() != null
                                ? cj.getStatus().getActive().size() : 0);
                        m.put("lastRun", cj.getStatus() != null ? cj.getStatus().getLastScheduleTime() : null);
                        m.put("createdAt", cj.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 CronJob 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 PersistentVolume 列表（集群级资源）
     *
     * @return PV 信息列表，含 name、storageClass、capacity、accessModes、reclaimPolicy、status、claimRef、createdAt
     */
    public List<Map<String, Object>> listPVs() {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            List<PersistentVolume> items = k8s().persistentVolumes().list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(pv -> pv.getMetadata().getName()))
                    .map(pv -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", pv.getMetadata().getName());
                        String cap = pv.getSpec() != null && pv.getSpec().getCapacity() != null
                                && pv.getSpec().getCapacity().get("storage") != null
                                ? pv.getSpec().getCapacity().get("storage").toString() : "-";
                        m.put("capacity", cap);
                        m.put("accessModes", pv.getSpec() != null && pv.getSpec().getAccessModes() != null
                                ? String.join(",", pv.getSpec().getAccessModes()) : "-");
                        m.put("reclaimPolicy", pv.getSpec() != null ? pv.getSpec().getPersistentVolumeReclaimPolicy() : "-");
                        m.put("storageClass", pv.getSpec() != null ? pv.getSpec().getStorageClassName() : "-");
                        m.put("status", pv.getStatus() != null ? pv.getStatus().getPhase() : "Unknown");
                        String claimRef = "-";
                        if (pv.getSpec() != null && pv.getSpec().getClaimRef() != null) {
                            var cr = pv.getSpec().getClaimRef();
                            claimRef = cr.getNamespace() + "/" + cr.getName();
                        }
                        m.put("claimRef", claimRef);
                        m.put("createdAt", pv.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 PV 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：列出 Endpoints 列表
     *
     * @param namespace 命名空间，为空时查所有命名空间
     * @return Endpoints 信息列表，含 name、namespace、addresses（IP:port 列表）、createdAt
     */
    public List<Map<String, Object>> listEndpoints(String namespace) {
        if (!clientHolder.isConnected()) {
            return List.of();
        }
        try {
            boolean allNs = namespace == null || namespace.isBlank();
            List<Endpoints> items = allNs
                    ? k8s().endpoints().inAnyNamespace().list().getItems()
                    : k8s().endpoints().inNamespace(namespace).list().getItems();
            return items.stream()
                    .sorted(Comparator.comparing(ep -> ep.getMetadata().getNamespace() + "/" + ep.getMetadata().getName()))
                    .map(ep -> {
                        Map<String, Object> m = new java.util.LinkedHashMap<>();
                        m.put("name", ep.getMetadata().getName());
                        m.put("namespace", ep.getMetadata().getNamespace());
                        List<String> addresses = new java.util.ArrayList<>();
                        if (ep.getSubsets() != null) {
                            for (var subset : ep.getSubsets()) {
                                if (subset.getAddresses() == null) continue;
                                List<String> ports = new java.util.ArrayList<>();
                                if (subset.getPorts() != null) {
                                    subset.getPorts().forEach(p -> ports.add(String.valueOf(p.getPort())));
                                }
                                for (var addr : subset.getAddresses()) {
                                    String entry = addr.getIp();
                                    if (!ports.isEmpty()) entry += ":" + String.join("/", ports);
                                    addresses.add(entry);
                                }
                            }
                        }
                        m.put("addresses", addresses);
                        m.put("createdAt", ep.getMetadata().getCreationTimestamp());
                        return m;
                    }).collect(Collectors.toList());
        } catch (Exception e) {
            log.warn("[K8s] 获取 Endpoints 列表失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：获取任意 K8s 资源的 YAML 表示
     *
     * @param kind      资源种类（Pod/Deployment/StatefulSet/DaemonSet/ReplicaSet/Job/CronJob/Service/Ingress/ConfigMap/Secret）
     * @param namespace 命名空间（集群级资源传空）
     * @param name      资源名称
     * @return YAML 字符串
     */
    public String getResourceYaml(String kind, String namespace, String name) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            HasMetadata resource = fetchResource(kind, namespace, name);
            if (resource == null) {
                throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
            }
            return Serialization.asYaml(resource);
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[K8s] 获取 YAML 失败: {}/{}/{}", kind, namespace, name, e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR, CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：将 YAML 应用到集群（replace 语义，等同于 kubectl apply）
     *
     * @param yamlContent YAML 字符串
     */
    public void applyResourceYaml(String yamlContent) {
        if (!clientHolder.isConnected()) {
            throw new HttpMessageException(HttpStatus.SERVICE_UNAVAILABLE, CommonExceptionEnum.K8S_NOT_CONNECTED);
        }
        try {
            HasMetadata resource = Serialization.unmarshal(
                    new ByteArrayInputStream(yamlContent.getBytes(StandardCharsets.UTF_8)));
            k8s().resource(resource).createOrReplace();
            log.info("[K8s] 应用 YAML: {}/{}/{}", resource.getKind(),
                    resource.getMetadata().getNamespace(), resource.getMetadata().getName());
        } catch (HttpMessageException e) {
            throw e;
        } catch (Exception e) {
            log.warn("[K8s] 应用 YAML 失败: {}", e.getMessage());
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST);
        }
    }

    /**
     * 功能说明：根据 Kind 获取单个 K8s 资源对象（内部辅助方法）
     *
     * @param kind      资源种类
     * @param namespace 命名空间
     * @param name      资源名称
     * @return HasMetadata 对象，未找到时返回 null
     */
    private HasMetadata fetchResource(String kind, String namespace, String name) {
        return switch (kind.toLowerCase()) {
            case "pod"         -> k8s().pods().inNamespace(namespace).withName(name).get();
            case "deployment"  -> k8s().apps().deployments().inNamespace(namespace).withName(name).get();
            case "statefulset" -> k8s().apps().statefulSets().inNamespace(namespace).withName(name).get();
            case "daemonset"   -> k8s().apps().daemonSets().inNamespace(namespace).withName(name).get();
            case "replicaset"  -> k8s().apps().replicaSets().inNamespace(namespace).withName(name).get();
            case "job"         -> k8s().batch().v1().jobs().inNamespace(namespace).withName(name).get();
            case "cronjob"     -> k8s().batch().v1().cronjobs().inNamespace(namespace).withName(name).get();
            case "service"     -> k8s().services().inNamespace(namespace).withName(name).get();
            case "ingress"     -> k8s().network().v1().ingresses().inNamespace(namespace).withName(name).get();
            case "configmap"   -> k8s().configMaps().inNamespace(namespace).withName(name).get();
            case "secret"      -> k8s().secrets().inNamespace(namespace).withName(name).get();
            case "persistentvolume", "pv"
                               -> k8s().persistentVolumes().withName(name).get();
            case "persistentvolumeclaim", "pvc"
                               -> k8s().persistentVolumeClaims().inNamespace(namespace).withName(name).get();
            case "namespace"   -> k8s().namespaces().withName(name).get();
            default -> {
                log.warn("[K8s] 未知资源类型: {}", kind);
                yield null;
            }
        };
    }

    private boolean isManagedByStation(Map<String, String> labels) {
        return labels != null && "ai-station".equals(labels.get("managed-by"));
    }

    private String resolveReplicaStatus(Integer desired, Integer ready) {
        if (desired == null) return "Unknown";
        if (ready >= desired) return "Running";
        if (ready > 0) return "Pending";
        return "Pending";
    }

    private String resolveJobStatus(io.fabric8.kubernetes.api.model.batch.v1.JobStatus js) {
        if (js == null) return "Pending";
        if (js.getSucceeded() != null && js.getSucceeded() > 0) return "Completed";
        if (js.getFailed() != null && js.getFailed() > 0) return "Failed";
        if (js.getActive() != null && js.getActive() > 0) return "Running";
        return "Pending";
    }

    private List<String> extractImages(io.fabric8.kubernetes.api.model.PodTemplateSpec template) {
        if (template == null || template.getSpec() == null
                || template.getSpec().getContainers() == null) {
            return List.of();
        }
        return template.getSpec().getContainers().stream()
                .map(io.fabric8.kubernetes.api.model.Container::getImage)
                .filter(img -> img != null && !img.isBlank())
                .collect(Collectors.toList());
    }

    private boolean isOomKilled(io.fabric8.kubernetes.api.model.ContainerState state) {
        return state != null && state.getTerminated() != null
                && "OOMKilled".equals(state.getTerminated().getReason());
    }
}
