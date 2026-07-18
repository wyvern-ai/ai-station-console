package com.wyvern.station.infrastructure.k8s.generator;

import io.fabric8.kubernetes.api.model.HasMetadata;
import io.fabric8.kubernetes.client.utils.Serialization;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 功能说明：通用 K8s 资源生成器，基于模板 manifests 字段做变量替换后直接解析为 Fabric8 资源对象
 *
 * <p>设计理念：模板的 {@code manifests} 节包含一段或多段原生 K8s YAML（以 {@code ---} 分隔），
 * 其中可通过 {@code {{ variableName }}} 占位符引用部署配置中的任意字段。
 * 生成器按以下步骤工作：</p>
 * <ol>
 *   <li>从 config 中读取 {@code _manifests}（由 {@link com.wyvern.station.app.service.impl.DeploymentServiceImpl}
 *       在调用前注入，内容为模板文件 manifests 节的原始文本）</li>
 *   <li>将 config 中所有键值对替换 manifests 中对应的 {@code {{ key }}} 占位符</li>
 *   <li>按 {@code ---} 切分多文档 YAML，逐一通过 Fabric8 {@link Serialization#unmarshal} 反序列化</li>
 *   <li>对未指定 namespace 的资源自动补全当前部署命名空间</li>
 * </ol>
 *
 * <h3>支持的占位符变量</h3>
 * <p>所有 config 键名均可用作占位符，常用内置变量：</p>
 * <ul>
 *   <li>{@code instanceName} — 实例名称（K8s 资源名）</li>
 *   <li>{@code namespace}    — 部署命名空间</li>
 *   <li>{@code replicas}     — 副本数</li>
 *   <li>{@code nodeName}     — 指定调度节点（可选）</li>
 * </ul>
 * <p>模板 schema 中定义的所有用户表单字段同样可在 manifests 中通过 {@code {{ fieldName }}} 引用。</p>
 *
 * <h3>条件块语法</h3>
 * <p>支持 {@code {{#if key}}...{{/if}}} 条件块：当 key 对应的值非空时输出块内容，否则整块删除。
 * 条件块在普通变量替换之前处理，块内可继续使用 {@code {{ key }}} 占位符。</p>
 * <pre>{@code
 * {{#if nodeName}}
 *         affinity:
 *           nodeAffinity:
 *             requiredDuringSchedulingIgnoredDuringExecution:
 *               nodeSelectorTerms:
 *                 - matchExpressions:
 *                     - key: kubernetes.io/hostname
 *                       operator: In
 *                       values:
 *                         - {{ nodeName }}
 * {{/if}}
 * }</pre>
 *
 * <h3>中间件连接信息注入方式</h3>
 * <p>推荐在中间件模板的 manifests 中创建 {@code Kind: Secret}，将连接地址、端口、密码等写入
 * {@code stringData}，字段形如：</p>
 * <pre>{@code
 * stringData:
 *   host: "{{ instanceName }}.{{ namespace }}.svc.cluster.local"
 *   port: "6379"
 *   password: "{{ password }}"
 *   url: "redis://:{{ password }}@{{ instanceName }}.{{ namespace }}.svc.cluster.local:6379"
 * }</pre>
 * <p>应用服务模板则通过 {@code envFrom.secretRef} 或 {@code env[].valueFrom.secretKeyRef}
 * 引用该 Secret，实现 K8s 原生的连接信息注入。</p>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 2.0
 */
@Slf4j
@Component
public class GenericK8sResourceGenerator extends AbstractK8sResourceGenerator {

    /**
     * 通用生成器的固定标识，供注册表识别并跳过普通注册流程
     */
    static final String GENERIC_TEMPLATE_KEY = "__generic__";

    /**
     * 占位符匹配模式：{{ variableName }}，支持两侧任意空白
     */
    private static final Pattern VAR_PATTERN = Pattern.compile("\\{\\{\\s*(\\w+)\\s*\\}\\}");

    /**
     * 条件块匹配模式：{{#if key}}...{{/if}}，跨行匹配
     */
    private static final Pattern IF_BLOCK_PATTERN =
            Pattern.compile("\\{\\{#if\\s+(\\w+)\\}\\}(.*?)\\{\\{/if\\}\\}", Pattern.DOTALL);

    @Override
    public String getTemplateKey() {
        return GENERIC_TEMPLATE_KEY;
    }

    @Override
    public WorkloadType getWorkloadType() {
        return WorkloadType.DEPLOYMENT;
    }

    /**
     * 功能说明：从 configMap 中的 {@code _resourceType} 字段解析实际工作负载类型
     *
     * @param config 部署配置（含 metadata 注入字段）
     * @return 工作负载类型
     */
    public WorkloadType resolveWorkloadType(Map<String, Object> config) {
        return resolveWorkloadTypeFromString(getString(config, "_resourceType", "Deployment"));
    }

    /**
     * 功能说明：生成 K8s 资源列表
     *
     * <p>读取 config 中的 {@code _manifests} 字段，对其中的 {@code {{ key }}} 占位符做字符串替换，
     * 然后将渲染结果按 {@code ---} 切分为多文档 YAML，逐一解析为 Fabric8 {@link HasMetadata} 对象。</p>
     *
     * @param instanceName 实例名称
     * @param namespace    命名空间
     * @param config       部署配置（含 _manifests、_resourceType 等注入字段及用户表单值）
     * @return K8s 资源对象列表
     */
    @Override
    public List<Object> generate(String instanceName, String namespace, Map<String, Object> config) {
        String manifests = getString(config, "_manifests", "");
        if (!StringUtils.hasText(manifests)) {
            log.warn("[GenericGenerator] 模板未包含 manifests 字段，返回空资源列表: {}/{}", namespace, instanceName);
            return List.of();
        }

        Map<String, Object> variables = new HashMap<>(config);
        variables.putIfAbsent("instanceName", instanceName);
        variables.putIfAbsent("namespace", namespace);

        String rendered = substituteVariables(substituteIfBlocks(manifests, variables), variables);
        log.debug("[GenericGenerator] 生成资源: {}/{}, manifests 长度: {}", namespace, instanceName, rendered.length());

        return parseManifests(rendered, namespace);
    }

    /**
     * 功能说明：处理模板中的 {@code {{#if key}}...{{/if}}} 条件块
     *
     * <p>key 对应的值非空时保留块内内容（去掉 {@code {{#if}}} / {@code {{/if}}} 标记本身），
     * 否则将整个条件块替换为空字符串。在变量替换之前调用。</p>
     *
     * @param template  含条件块的模板字符串
     * @param variables 变量值 Map
     * @return 处理后的字符串
     */
    private String substituteIfBlocks(String template, Map<String, Object> variables) {
        StringBuffer sb = new StringBuffer();
        Matcher m = IF_BLOCK_PATTERN.matcher(template);
        while (m.find()) {
            String key = m.group(1);
            String content = m.group(2);
            Object value = variables.get(key);
            boolean hasValue = value != null && StringUtils.hasText(value.toString());
            m.appendReplacement(sb, Matcher.quoteReplacement(hasValue ? content : ""));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 功能说明：将模板字符串中所有 {@code {{ key }}} 替换为对应的配置值
     *
     * <p>未找到的占位符变量替换为空字符串。替换使用 {@link Matcher#quoteReplacement}
     * 防止值中含有反斜杠或美元符号时引发异常。</p>
     *
     * @param template  含占位符的模板字符串
     * @param variables 变量值 Map
     * @return 替换后的字符串
     */
    private String substituteVariables(String template, Map<String, Object> variables) {
        StringBuffer sb = new StringBuffer();
        Matcher m = VAR_PATTERN.matcher(template);
        while (m.find()) {
            String key = m.group(1);
            Object value = variables.get(key);
            String replacement = (value != null) ? value.toString() : "";
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /**
     * 功能说明：将渲染后的多文档 YAML 字符串解析为 Fabric8 HasMetadata 对象列表
     *
     * <p>按 {@code ---}（单独占一行）切分文档，逐一调用
     * {@link Serialization#unmarshal(java.io.InputStream)} 解析。
     * 若解析得到的资源未指定 namespace，则补全为 {@code defaultNamespace}。</p>
     *
     * @param yamlText         渲染后的多文档 YAML 字符串
     * @param defaultNamespace 未指定 namespace 时的默认值
     * @return Fabric8 K8s 资源对象列表
     */
    private List<Object> parseManifests(String yamlText, String defaultNamespace) {
        List<Object> resources = new ArrayList<>();
        String[] docs = yamlText.split("(?m)^---\\s*$");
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
                    log.debug("[GenericGenerator] 解析资源: {}/{}",
                            resource.getKind(),
                            resource.getMetadata() != null ? resource.getMetadata().getName() : "<unknown>");
                }
            } catch (Exception e) {
                log.error("[GenericGenerator] manifest 文档解析失败: {}", e.getMessage(), e);
            }
        }
        return resources;
    }

    /**
     * 功能说明：将资源类型字符串解析为 WorkloadType 枚举
     *
     * @param resourceType 资源类型字符串（Deployment / StatefulSet / Job），null 返回 DEPLOYMENT
     * @return 对应的 WorkloadType
     */
    public static WorkloadType resolveWorkloadTypeFromString(String resourceType) {
        if (resourceType == null) {
            return WorkloadType.DEPLOYMENT;
        }
        return switch (resourceType) {
            case "StatefulSet" -> WorkloadType.STATEFUL_SET;
            case "Job"         -> WorkloadType.JOB;
            default            -> WorkloadType.DEPLOYMENT;
        };
    }
}
