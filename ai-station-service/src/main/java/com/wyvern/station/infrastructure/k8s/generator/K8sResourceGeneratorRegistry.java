package com.wyvern.station.infrastructure.k8s.generator;

import com.wyvern.station.common.template.TemplateYamlParser;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 功能说明：K8s 资源生成器注册表
 *
 * <p>在 Spring 容器启动时自动扫描所有 {@link AbstractK8sResourceGenerator} Bean，
 * 将非通用生成器按 templateKey 存入 Map。通用生成器 {@link GenericK8sResourceGenerator}
 * 单独保存，作为所有自定义模板的兜底实现。</p>
 *
 * <h3>工作负载类型解析优先级</h3>
 * <ol>
 *   <li>从 {@code configJson} 中读取 {@code _resourceType}（与本次部署实际资源类型一致，优先于模板默认值）</li>
 *   <li>从硬编码生成器的 {@code getWorkloadType()} 获取</li>
 *   <li>从数据库中查询模板 YAML 并提取 metadata.resourceType（旧部署记录兼容）</li>
 *   <li>以上均失败时默认返回 {@link AbstractK8sResourceGenerator.WorkloadType#DEPLOYMENT}</li>
 * </ol>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class K8sResourceGeneratorRegistry {

    /**
     * 由 Spring 自动注入所有 AbstractK8sResourceGenerator 子类
     */
    private final List<AbstractK8sResourceGenerator> generators;

    /**
     * 通用生成器，处理所有没有硬编码实现的模板
     */
    private final GenericK8sResourceGenerator genericGenerator;

    /**
     * Jackson ObjectMapper，解析 configJson 中的 _resourceType 字段
     */
    private final ObjectMapper objectMapper;

    /**
     * 模板 DAO，仅在 configJson 中找不到 _resourceType 时作为最后兜底查询
     */
    private final AppTemplateDaoService appTemplateDaoService;

    /**
     * YAML 解析器，从模板 YAML 中提取 metadata.resourceType
     */
    private final TemplateYamlParser templateYamlParser;

    /**
     * 注册表：templateKey -> 硬编码生成器（移除硬编码生成器后此 Map 为空）
     */
    private final Map<String, AbstractK8sResourceGenerator> registry = new HashMap<>();

    /**
     * WorkloadType 缓存：避免因旧部署记录反复查数据库
     * key=templateKey，value=WorkloadType
     */
    private final Map<String, AbstractK8sResourceGenerator.WorkloadType> workloadTypeCache =
            new ConcurrentHashMap<>();

    /**
     * 功能说明：Spring 容器初始化完成后自动注册所有硬编码生成器，跳过通用生成器
     */
    @PostConstruct
    public void init() {
        for (AbstractK8sResourceGenerator generator : generators) {
            String key = generator.getTemplateKey();
            if (GenericK8sResourceGenerator.GENERIC_TEMPLATE_KEY.equals(key)) {
                continue;
            }
            registry.put(key, generator);
            log.info("[GeneratorRegistry] 注册 K8s 资源生成器: {}", key);
        }
        log.info("[GeneratorRegistry] 共注册 {} 个硬编码生成器，通用生成器已就绪", registry.size());
    }

    /**
     * 功能说明：按 templateKey 查找硬编码生成器（不含通用生成器兜底）
     *
     * @param templateKey 模板标识
     * @return 对应的硬编码生成器，不存在时返回 {@link Optional#empty()}
     */
    public Optional<AbstractK8sResourceGenerator> find(String templateKey) {
        return Optional.ofNullable(registry.get(templateKey));
    }

    /**
     * 功能说明：按 templateKey 查找生成器，找不到时兜底返回通用生成器
     *
     * @param templateKey 模板标识
     * @return 硬编码生成器或通用生成器，永远不为 null
     */
    public AbstractK8sResourceGenerator findOrGeneric(String templateKey) {
        AbstractK8sResourceGenerator specific = registry.get(templateKey);
        if (specific != null) {
            return specific;
        }
        log.debug("[GeneratorRegistry] 未找到 {} 的硬编码生成器，使用通用生成器", templateKey);
        return genericGenerator;
    }

    /**
     * 功能说明：解析指定部署记录的工作负载类型
     *
     * <p>按以下优先级依次尝试，获取到即返回：</p>
     * <ol>
     *   <li>{@code configJson} 中的 {@code _resourceType}（新部署记录在 deploy 时已注入）</li>
     *   <li>硬编码生成器的 {@code getWorkloadType()}</li>
     *   <li>数据库中模板 YAML 的 {@code metadata.resourceType}（旧部署记录兼容，结果缓存）</li>
     *   <li>默认 {@link AbstractK8sResourceGenerator.WorkloadType#DEPLOYMENT}</li>
     * </ol>
     *
     * @param templateKey 模板标识
     * @param configJson  部署记录存储的 configJson
     * @return 工作负载类型
     */
    public AbstractK8sResourceGenerator.WorkloadType resolveWorkloadType(
            String templateKey, String configJson) {
        // 1. 部署记录中的 _resourceType 优先（与集群中实际创建的资源类型一致）
        if (StringUtils.hasText(configJson)) {
            try {
                Map<?, ?> config = objectMapper.readValue(configJson, Map.class);
                Object rt = config.get("_resourceType");
                if (rt != null && StringUtils.hasText(rt.toString())) {
                    return GenericK8sResourceGenerator.resolveWorkloadTypeFromString(rt.toString());
                }
            } catch (Exception e) {
                log.warn("[GeneratorRegistry] 解析 configJson 失败: {}", e.getMessage());
            }
        }

        // 2. 硬编码生成器
        Optional<AbstractK8sResourceGenerator> specific = find(templateKey);
        if (specific.isPresent()) {
            return specific.get().getWorkloadType();
        }

        // 3. 兜底：从数据库查询模板 YAML（旧部署记录兼容），结果缓存避免频繁查库
        return workloadTypeCache.computeIfAbsent(templateKey, key -> {
            try {
                AppTemplateEntity template = appTemplateDaoService.findByTemplateKey(key);
                if (template != null && StringUtils.hasText(template.getTemplateYaml())) {
                    Map<String, Object> metadata =
                            templateYamlParser.extractMetadata(template.getTemplateYaml());
                    Object rt = metadata.get("resourceType");
                    if (rt != null) {
                        log.debug("[GeneratorRegistry] 从模板 YAML 解析 WorkloadType: {} -> {}",
                                key, rt);
                        return GenericK8sResourceGenerator.resolveWorkloadTypeFromString(rt.toString());
                    }
                }
            } catch (Exception e) {
                log.warn("[GeneratorRegistry] 查询模板 YAML 失败: templateKey={}, err={}",
                        key, e.getMessage());
            }
            return AbstractK8sResourceGenerator.WorkloadType.DEPLOYMENT;
        });
    }

    /**
     * 功能说明：判断是否存在指定模板的硬编码生成器
     *
     * @param templateKey 模板标识
     * @return true=存在硬编码生成器，false=将使用通用生成器
     */
    public boolean contains(String templateKey) {
        return registry.containsKey(templateKey);
    }
}
