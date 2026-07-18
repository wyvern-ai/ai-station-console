package com.wyvern.station.common.template;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 功能说明：模板 YAML 合法性校验工具
 *
 * <p>对统一模板 YAML 中的 {@code schema} 节进行基础结构校验，
 * 确保前端 form-render 渲染器可正常解析。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SchemaValidator {

    private final TemplateYamlParser templateYamlParser;

    /**
     * 功能说明：校验模板 YAML 是否包含合法的 schema 节
     *
     * @param templateYaml 统一模板 YAML 字符串
     * @return true=合法，false=非法
     */
    public boolean isValid(String templateYaml) {
        if (!StringUtils.hasText(templateYaml)) {
            return false;
        }
        return templateYamlParser.isSchemaValid(templateYaml);
    }

    /**
     * 功能说明：校验模板 YAML，不合法时抛出 IllegalArgumentException
     *
     * @param templateYaml 统一模板 YAML 字符串
     * @throws IllegalArgumentException schema 节不合法时抛出
     */
    public void validateOrThrow(String templateYaml) {
        if (!isValid(templateYaml)) {
            throw new IllegalArgumentException(
                    "模板 YAML 中 schema 节格式非法，必须包含 type 或 properties 字段");
        }
    }
}
