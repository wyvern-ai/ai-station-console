package com.wyvern.station.common.template;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;
import org.springframework.util.FileCopyUtils;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 功能说明：内置应用模板加载器
 *
 * <p>从 classpath:templates/ 目录扫描所有 {@code template-*.yaml} 文件，
 * 解析为模板 Map 列表供初始化导入使用。每个 Map 包含：</p>
 * <ul>
 *   <li>顶层字段：{@code templateKey / name / category / description / icon / version}</li>
 *   <li>{@code templateYaml}：原始 YAML 文本，存储于 {@code app_template.template_yaml} 列</li>
 * </ul>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppTemplateLoader {

    private final TemplateYamlParser templateYamlParser;

    @Value("${station.template.classpath-dir:templates}")
    private String classpathDir;

    @Value("${station.template.reload-on-access:false}")
    private boolean reloadOnAccess;

    /**
     * 加载到内存的模板列表（key=templateKey, value=完整模板数据）
     */
    private List<Map<String, Object>> cachedTemplates;

    /**
     * 功能说明：应用启动后自动预加载所有内置模板
     */
    @PostConstruct
    public void preload() {
        try {
            cachedTemplates = loadFromClasspath();
            log.info("[TemplateLoader] 预加载内置模板 {} 个", cachedTemplates.size());
        } catch (IOException e) {
            log.warn("[TemplateLoader] 内置模板预加载失败，将在首次访问时重试：{}", e.getMessage());
            cachedTemplates = new ArrayList<>();
        }
    }

    /**
     * 功能说明：获取所有内置模板定义列表
     *
     * @return 模板定义列表，每项包含顶层字段及 templateYaml 原始文本
     * @throws IOException 读取失败时抛出
     */
    public List<Map<String, Object>> loadAll() throws IOException {
        if (reloadOnAccess || cachedTemplates == null || cachedTemplates.isEmpty()) {
            cachedTemplates = loadFromClasspath();
        }
        return cachedTemplates;
    }

    /**
     * 功能说明：从 classpath 扫描并解析所有 template-*.yaml 文件
     *
     * <p>每个文件被解析为顶层字段 Map，同时附加 {@code templateYaml} 原始文本。</p>
     *
     * @return 模板定义列表
     * @throws IOException 读取失败时抛出
     */
    private List<Map<String, Object>> loadFromClasspath() throws IOException {
        List<Map<String, Object>> templates = new ArrayList<>();
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        Resource[] resources = resolver.getResources("classpath:" + classpathDir + "/template-*.yaml");

        for (Resource resource : resources) {
            try {
                String yamlText = readResourceText(resource);
                Map<String, Object> parsed = templateYamlParser.parseAll(yamlText);
                // 顶层元数据（templateKey/name/category/description/icon/version）已单独存入各 DB 列，
                // template_yaml 列只存技术三节（metadata/schema/manifests），与前端编辑格式保持一致
                try {
                    parsed.put("templateYaml", templateYamlParser.extractTechnicalYaml(parsed));
                } catch (Exception ex) {
                    log.warn("[TemplateLoader] 提取技术三节失败，回退使用全文: {} - {}",
                            resource.getFilename(), ex.getMessage());
                    parsed.put("templateYaml", yamlText);
                }
                templates.add(parsed);
                log.debug("[TemplateLoader] 加载模板: {}", resource.getFilename());
            } catch (Exception e) {
                log.error("[TemplateLoader] 解析模板文件失败: {}，错误：{}",
                        resource.getFilename(), e.getMessage());
            }
        }
        return templates;
    }

    /**
     * 功能说明：将 Spring Resource 内容读取为 UTF-8 字符串
     *
     * @param resource Spring Resource
     * @return 文件内容字符串
     * @throws IOException 读取失败时抛出
     */
    private String readResourceText(Resource resource) throws IOException {
        try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
            return FileCopyUtils.copyToString(reader);
        }
    }
}
