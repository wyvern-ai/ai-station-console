package com.wyvern.station.app.convert;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.common.enumeration.AppTemplateCategoryEnum;
import com.wyvern.station.common.enumeration.AppTemplateStatusEnum;
import com.wyvern.station.common.enumeration.AppTemplateTypeEnum;
import com.wyvern.station.common.template.TemplateYamlParser;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import java.util.Map;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 功能说明：应用模板对象转换器
 *
 * <p>负责在 {@link AppTemplateEntity}、{@link AppTemplateCreateRequest}、
 * {@link AppTemplateResponse} 之间进行字段映射，并在响应对象中自动提取
 * {@code schemaJson} 以供前端表单渲染器使用。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AppTemplateConvert {

    private final TemplateYamlParser templateYamlParser;

    /**
     * 功能说明：将创建请求转为实体对象（状态默认为 active）
     *
     * @param request 创建请求
     * @return AppTemplateEntity 实体
     */
    public AppTemplateEntity toEntity(AppTemplateCreateRequest request) {
        AppTemplateEntity entity = new AppTemplateEntity();
        entity.setTemplateKey(request.getTemplateKey());
        entity.setName(request.getName());
        entity.setCategory(request.getCategory());
        entity.setDescription(request.getDescription());
        entity.setIcon(request.getIcon());
        entity.setVersion(StringUtils.hasText(request.getVersion()) ? request.getVersion() : "1.0.0");
        entity.setTemplateYaml(request.getTemplateYaml());
        entity.setTemplateType(StringUtils.hasText(request.getTemplateType())
                ? request.getTemplateType() : AppTemplateTypeEnum.BUSINESS.getCode());
        entity.setStatus(AppTemplateStatusEnum.ACTIVE.getCode());
        return entity;
    }

    /**
     * 功能说明：将实体对象转为响应 VO
     *
     * <p>同时从 {@code templateYaml} 中自动提取 {@code schemaJson}，
     * 使前端部署向导表单无需解析 YAML 即可渲染表单字段。</p>
     *
     * @param entity 实体
     * @return AppTemplateResponse VO
     */
    public AppTemplateResponse toResponse(AppTemplateEntity entity) {
        AppTemplateResponse response = new AppTemplateResponse();
        response.setId(entity.getId());
        response.setTemplateKey(entity.getTemplateKey());
        response.setName(entity.getName());
        response.setCategory(entity.getCategory());
        response.setCategoryDisplayName(AppTemplateCategoryEnum.displayNameOf(entity.getCategory()));
        response.setDescription(entity.getDescription());
        response.setIcon(entity.getIcon());
        response.setVersion(entity.getVersion());
        response.setTemplateYaml(entity.getTemplateYaml());
        response.setTemplateType(entity.getTemplateType());
        response.setTemplateTypeDisplayName(AppTemplateTypeEnum.displayNameOf(entity.getTemplateType()));
        response.setStatus(entity.getStatus());
        response.setStatusDisplayName(AppTemplateStatusEnum.displayNameOf(entity.getStatus()));
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        // 从 YAML 提取 schemaJson 和 resourceType，供前端直接使用
        if (StringUtils.hasText(entity.getTemplateYaml())) {
            try {
                response.setSchemaJson(templateYamlParser.extractSchemaJson(entity.getTemplateYaml()));
            } catch (Exception e) {
                log.warn("[TemplateConvert] 提取 schemaJson 失败: templateKey={}, err={}",
                        entity.getTemplateKey(), e.getMessage());
            }
            try {
                Map<String, Object> metadata = templateYamlParser.extractMetadata(entity.getTemplateYaml());
                Object resourceType = metadata.get("resourceType");
                if (resourceType != null) {
                    response.setResourceType(resourceType.toString());
                }
                Object defaultNs = metadata.get("defaultNamespace");
                if (defaultNs != null) {
                    response.setDefaultNamespace(defaultNs.toString());
                }
            } catch (Exception e) {
                log.warn("[TemplateConvert] 提取 metadata 失败: templateKey={}, err={}",
                        entity.getTemplateKey(), e.getMessage());
            }
        }
        return response;
    }
}
