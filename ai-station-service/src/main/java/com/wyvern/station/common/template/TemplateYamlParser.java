package com.wyvern.station.common.template;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 功能说明：统一模板 YAML 解析工具
 *
 * <p>统一模板格式将原来分散的 schemaJson 与 metadataJson 合并为单一 YAML 文件，格式如下：</p>
 * <pre>{@code
 * templateKey: my-service
 * name: 我的服务
 * category: AI服务
 * description: 服务说明
 * icon: /icons/my.svg
 * version: "1.0.0"
 *
 * # 部署元数据：驱动后端通用生成器
 * metadata:
 *   resourceType: Deployment        # Deployment / StatefulSet / Job
 *   supportGpu: false
 *   containerPort: 8080
 *   createService: true
 *   storageClass: ""
 *   volumeMountPath: /data
 *
 * # 表单 Schema：驱动前端动态表单渲染
 * schema:
 *   type: object
 *   required:
 *     - instanceName
 *     - image
 *   properties:
 *     instanceName:
 *       type: string
 *       title: 实例名称
 *     image:
 *       type: string
 *       title: 镜像地址
 * }</pre>
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TemplateYamlParser {

    private final ObjectMapper objectMapper;

    /**
     * 功能说明：从模板 YAML 中提取 metadata 节，返回键值 Map
     *
     * <p>返回的 Map 将被 DeploymentService 以 {@code _} 前缀注入到 configMap，
     * 供 {@link com.wyvern.station.infrastructure.k8s.generator.GenericK8sResourceGenerator} 读取。</p>
     *
     * @param templateYaml 模板 YAML 字符串
     * @return metadata Map，解析失败或不存在时返回空 Map
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> extractMetadata(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = parseYaml(templateYaml);
            Object metadata = parsed.get("metadata");
            if (metadata instanceof Map<?, ?> m) {
                return (Map<String, Object>) m;
            }
        } catch (Exception e) {
            log.warn("[TemplateYaml] 提取 metadata 失败: {}", e.getMessage());
        }
        return Map.of();
    }

    /**
     * 功能说明：从模板 YAML 中提取 schema 节并序列化为 JSON 字符串
     *
     * <p>返回的 JSON 字符串与原来的 schemaJson 格式兼容，前端表单渲染器可直接使用。</p>
     *
     * @param templateYaml 模板 YAML 字符串
     * @return JSON Schema 字符串，提取失败时返回 null
     */
    public String extractSchemaJson(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return null;
        }
        try {
            Map<String, Object> parsed = parseYaml(templateYaml);
            Object schema = parsed.get("schema");
            if (schema == null) {
                return null;
            }
            return objectMapper.writeValueAsString(schema);
        } catch (Exception e) {
            log.warn("[TemplateYaml] 提取 schema 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 功能说明：将模板 YAML 解析为完整的键值 Map（包含顶层字段及 metadata / schema 节）
     *
     * @param templateYaml 模板 YAML 字符串
     * @return 解析结果 Map
     * @throws IllegalArgumentException 解析失败时抛出
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> parseAll(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            throw new IllegalArgumentException("模板 YAML 不能为空");
        }
        Map<String, Object> result = parseYaml(templateYaml);
        if (result == null) {
            throw new IllegalArgumentException("模板 YAML 解析结果为空，请检查格式");
        }
        return result;
    }

    /**
     * 功能说明：从模板 YAML 中提取 manifests 节，返回原始多文档 YAML 字符串
     *
     * <p>manifests 节使用 YAML 字面块标量（{@code |}）包含一段或多段原生 K8s YAML，
     * 文档之间以 {@code ---} 分隔。提取后由
     * {@link com.wyvern.station.infrastructure.k8s.generator.GenericK8sResourceGenerator}
     * 做变量替换和解析。</p>
     *
     * @param templateYaml 模板 YAML 字符串
     * @return manifests 字符串，不存在时返回 null
     */
    public String extractManifests(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return null;
        }
        try {
            Map<String, Object> parsed = parseYaml(templateYaml);
            Object manifests = parsed.get("manifests");
            return manifests != null ? manifests.toString() : null;
        } catch (Exception e) {
            log.warn("[TemplateYaml] 提取 manifests 失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 功能说明：验证模板 YAML 是否包含合法的 schema 节
     *
     * @param templateYaml 模板 YAML 字符串
     * @return true=合法，false=不合法
     */
    public boolean isSchemaValid(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return false;
        }
        try {
            Map<String, Object> parsed = parseYaml(templateYaml);
            if (!(parsed.get("schema") instanceof Map<?, ?> schema)) {
                return false;
            }
            return schema.containsKey("type") || schema.containsKey("properties");
        } catch (Exception e) {
            log.debug("[TemplateYaml] Schema 校验失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 功能说明：从已解析的模板 Map 中提取技术三节（metadata / schema / manifests），序列化为 YAML 字符串
     *
     * <p>用于内置模板同步时拆分：顶层元数据字段（templateKey / name / category / description / icon / version）
     * 单独存入 DB 各列，{@code template_yaml} 列只保存技术内容，与前端新建模板的编辑格式保持一致。</p>
     *
     * @param parsed 已解析的完整模板 Map（由 {@link #parseAll} 返回）
     * @return 只含 metadata / schema / manifests 三节的 YAML 字符串
     */
    public String extractTechnicalYaml(Map<String, Object> parsed) {
        Map<String, Object> technical = new LinkedHashMap<>();
        for (String key : List.of("metadata", "schema", "manifests")) {
            if (parsed.containsKey(key)) {
                technical.put(key, parsed.get(key));
            }
        }
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setIndent(2);
        return new Yaml(opts).dump(technical);
    }

    /**
     * 功能说明：从模板 YAML 的 schema.properties 中提取所有名称含 "password" 的字段 key
     *
     * <p>用于在部署时对未填写的密码字段自动生成安全随机值。</p>
     *
     * @param templateYaml 模板 YAML 字符串
     * @return 含 "password"（忽略大小写）的属性 key 集合，解析失败时返回空集合
     */
    @SuppressWarnings("unchecked")
    public Set<String> extractPasswordFieldKeys(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return Set.of();
        }
        try {
            Map<String, Object> parsed = parseYaml(templateYaml);
            if (!(parsed.get("schema") instanceof Map<?, ?> schema)) {
                return Set.of();
            }
            if (!(schema.get("properties") instanceof Map<?, ?> props)) {
                return Set.of();
            }
            return props.keySet().stream()
                    .map(Object::toString)
                    .filter(k -> k.toLowerCase().contains("password"))
                    .collect(Collectors.toSet());
        } catch (Exception e) {
            log.warn("[TemplateYaml] 提取密码字段失败: {}", e.getMessage());
            return Set.of();
        }
    }

    /**
     * 功能说明：使用 SnakeYAML SafeConstructor 安全解析 YAML 字符串
     *
     * <p>SafeConstructor 禁止实例化任意 Java 类，防止 YAML 反序列化注入攻击。</p>
     *
     * @param yamlText YAML 字符串
     * @return 解析结果 Map
     */
    @SuppressWarnings("unchecked")
    private Map<String, Object> parseYaml(String yamlText) {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()));
        return (Map<String, Object>) yaml.load(yamlText);
    }
}
