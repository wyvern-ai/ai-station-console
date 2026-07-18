package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateCopyRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateFilter;
import com.wyvern.station.adapter.vo.request.AppTemplateUpdateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateMetaResponse;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.adapter.vo.response.EnumOptionResponse;
import com.wyvern.station.app.convert.AppTemplateConvert;
import com.wyvern.station.app.service.AppTemplateService;
import com.wyvern.station.common.enumeration.AppTemplateCategoryEnum;
import com.wyvern.station.common.enumeration.AppTemplateExceptionEnum;
import com.wyvern.station.common.enumeration.AppTemplateStatusEnum;
import com.wyvern.station.common.enumeration.AppTemplateTypeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.FilterParser;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.common.template.AppTemplateLoader;
import com.wyvern.station.common.template.SchemaValidator;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 功能说明：应用模板服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AppTemplateServiceImpl implements AppTemplateService {

    private final AppTemplateDaoService appTemplateDaoService;
    private final AppTemplateConvert appTemplateConvert;
    private final SchemaValidator schemaValidator;
    private final AppTemplateLoader appTemplateLoader;

    @Override
    public AppTemplateMetaResponse getMeta() {
        List<EnumOptionResponse> statuses = Arrays.stream(AppTemplateStatusEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        List<EnumOptionResponse> categories = Arrays.stream(AppTemplateCategoryEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        List<EnumOptionResponse> templateTypes = Arrays.stream(AppTemplateTypeEnum.values())
                .map(e -> new EnumOptionResponse(e.getCode(), e.getDisplayName()))
                .collect(Collectors.toList());
        AppTemplateMetaResponse meta = new AppTemplateMetaResponse();
        meta.setStatuses(statuses);
        meta.setCategories(categories);
        meta.setTemplateTypes(templateTypes);
        return meta;
    }

    @Override
    public AppTemplateResponse getById(Long id) {
        AppTemplateEntity entity = appTemplateDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        return appTemplateConvert.toResponse(entity);
    }

    @Override
    public AppTemplateResponse getByTemplateKey(String templateKey) {
        AppTemplateEntity entity = appTemplateDaoService.findByTemplateKey(templateKey);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        return appTemplateConvert.toResponse(entity);
    }

    @Override
    public PageResponse<AppTemplateResponse> getPage(int page, int size, String orderBy,
                                                      String orderDirection, AppTemplateFilter filter) {
        List<Filter> filters = FilterParser.parseFromObject(filter);
        PageInfo<AppTemplateEntity> pageInfo = appTemplateDaoService.selectPage(page, size, filters, orderBy, orderDirection);
        return PageResponse.toPageResponseByPageHelper(pageInfo, entities -> entities.stream()
                .map(appTemplateConvert::toResponse)
                .collect(Collectors.toList()));
    }

    @Override
    public List<AppTemplateResponse> listActive() {
        AppTemplateFilter filter = new AppTemplateFilter();
        filter.setStatusEq(AppTemplateStatusEnum.ACTIVE.getCode());
        List<Filter> filters = FilterParser.parseFromObject(filter);
        return appTemplateDaoService.selectList(filters, "name", "asc").stream()
                .map(appTemplateConvert::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public AppTemplateResponse create(AppTemplateCreateRequest request) {
        validateTemplateYaml(request.getTemplateYaml());
        AppTemplateEntity existing = appTemplateDaoService.findByTemplateKey(request.getTemplateKey());
        if (existing != null) {
            throw new HttpMessageException(HttpStatus.CONFLICT, AppTemplateExceptionEnum.TEMPLATE_KEY_EXISTS);
        }
        AppTemplateEntity entity = appTemplateConvert.toEntity(request);
        return appTemplateConvert.toResponse(appTemplateDaoService.insert(entity));
    }

    @Override
    public void update(Long id, AppTemplateUpdateRequest request) {
        AppTemplateEntity entity = appTemplateDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        if (StringUtils.hasText(request.getTemplateYaml())) {
            validateTemplateYaml(request.getTemplateYaml());
            entity.setTemplateYaml(request.getTemplateYaml());
        }
        if (StringUtils.hasText(request.getName())) {
            entity.setName(request.getName());
        }
        if (StringUtils.hasText(request.getCategory())) {
            entity.setCategory(request.getCategory());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getIcon() != null) {
            entity.setIcon(request.getIcon());
        }
        if (StringUtils.hasText(request.getVersion())) {
            entity.setVersion(request.getVersion());
        }
        if (StringUtils.hasText(request.getTemplateType())) {
            if (AppTemplateTypeEnum.fromCode(request.getTemplateType()) == null) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                        AppTemplateExceptionEnum.TEMPLATE_STATUS_INVALID);
            }
            entity.setTemplateType(request.getTemplateType());
        }
        if (StringUtils.hasText(request.getStatus())) {
            if (AppTemplateStatusEnum.fromCode(request.getStatus()) == null) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                        AppTemplateExceptionEnum.TEMPLATE_STATUS_INVALID);
            }
            entity.setStatus(request.getStatus());
        }
        appTemplateDaoService.updateById(id, entity);
    }

    @Override
    public void changeStatus(Long id, String status) {
        if (AppTemplateStatusEnum.fromCode(status) == null) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                    AppTemplateExceptionEnum.TEMPLATE_STATUS_INVALID);
        }
        AppTemplateEntity entity = appTemplateDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        entity.setStatus(status);
        appTemplateDaoService.updateById(id, entity);
    }

    @Override
    public AppTemplateResponse copy(Long id, AppTemplateCopyRequest request) {
        AppTemplateEntity source = appTemplateDaoService.getById(id);
        if (source == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        AppTemplateEntity existing = appTemplateDaoService.findByTemplateKey(request.getTemplateKey());
        if (existing != null) {
            throw new HttpMessageException(HttpStatus.CONFLICT, AppTemplateExceptionEnum.TEMPLATE_KEY_EXISTS);
        }
        AppTemplateEntity newEntity = new AppTemplateEntity();
        newEntity.setTemplateKey(request.getTemplateKey());
        newEntity.setName(request.getName());
        newEntity.setCategory(source.getCategory());
        newEntity.setDescription(source.getDescription());
        newEntity.setIcon(source.getIcon());
        newEntity.setVersion("1.0.0");
        newEntity.setTemplateYaml(source.getTemplateYaml());
        newEntity.setTemplateType(StringUtils.hasText(request.getTemplateType())
                ? request.getTemplateType() : AppTemplateTypeEnum.BUSINESS.getCode());
        newEntity.setStatus(AppTemplateStatusEnum.ACTIVE.getCode());
        return appTemplateConvert.toResponse(appTemplateDaoService.insert(newEntity));
    }

    @Override
    public void deleteById(Long id) {
        AppTemplateEntity entity = appTemplateDaoService.getById(id);
        if (entity == null) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, AppTemplateExceptionEnum.TEMPLATE_NOT_FOUND);
        }
        appTemplateDaoService.deleteById(id);
    }

    @Override
    public int syncBuiltinTemplates(boolean force) {
        try {
            List<Map<String, Object>> templates = appTemplateLoader.loadAll();
            if (templates.isEmpty()) {
                return 0;
            }

            // 1. 收集所有有效的 templateKey
            List<String> allKeys = templates.stream()
                    .map(t -> (String) t.get("templateKey"))
                    .filter(StringUtils::hasText)
                    .toList();

            // 2. 一次批量查询已存在记录，key → entity
            Map<String, AppTemplateEntity> existingMap = appTemplateDaoService.findByTemplateKeys(allKeys)
                    .stream()
                    .collect(Collectors.toMap(AppTemplateEntity::getTemplateKey, e -> e));

            List<AppTemplateEntity> toInsert = new ArrayList<>();
            int updateCount = 0;

            for (Map<String, Object> tmpl : templates) {
                String templateKey = (String) tmpl.get("templateKey");
                if (!StringUtils.hasText(templateKey)) {
                    continue;
                }

                AppTemplateEntity entity = new AppTemplateEntity();
                entity.setTemplateKey(templateKey);
                entity.setName((String) tmpl.getOrDefault("name", templateKey));
                entity.setCategory((String) tmpl.getOrDefault("category", "通用"));
                entity.setDescription((String) tmpl.get("description"));
                entity.setIcon((String) tmpl.get("icon"));
                entity.setVersion((String) tmpl.getOrDefault("version", "1.0.0"));
                entity.setTemplateYaml((String) tmpl.get("templateYaml"));

                AppTemplateEntity existing = existingMap.get(templateKey);
                if (existing == null) {
                    // 新模板：插入；优先读 YAML 声明的 templateType，未声明则默认 GENERIC
                    String yamlType = (String) tmpl.get("templateType");
                    AppTemplateTypeEnum resolvedType = AppTemplateTypeEnum.fromCode(yamlType);
                    entity.setTemplateType(resolvedType != null
                            ? resolvedType.getCode() : AppTemplateTypeEnum.GENERIC.getCode());
                    entity.setStatus(AppTemplateStatusEnum.ACTIVE.getCode());
                    toInsert.add(entity);
                    log.info("[TemplateSync] 准备导入内置模板: {}", templateKey);
                } else if (force) {
                    // 已存在且 force=true：覆盖元数据和 templateYaml
                    // YAML 明确声明了 templateType 则同步更新，否则保留数据库现有值（尊重用户手动修改）
                    String yamlType = (String) tmpl.get("templateType");
                    AppTemplateTypeEnum resolvedType = AppTemplateTypeEnum.fromCode(yamlType);
                    entity.setTemplateType(resolvedType != null
                            ? resolvedType.getCode() : existing.getTemplateType());
                    appTemplateDaoService.updateById(existing.getId(), entity);
                    updateCount++;
                    log.info("[TemplateSync] 强制覆盖内置模板: {}", templateKey);
                }
            }

            if (!toInsert.isEmpty()) {
                appTemplateDaoService.insertBatch(toInsert);
                log.info("[TemplateSync] 批量导入内置模板 {} 条", toInsert.size());
            }
            return toInsert.size() + updateCount;
        } catch (Exception e) {
            log.error("[TemplateSync] 内置模板同步失败", e);
            throw new HttpMessageException(HttpStatus.INTERNAL_SERVER_ERROR,
                    CommonExceptionEnum.INTERNAL_ERROR);
        }
    }

    /**
     * 功能说明：校验统一模板 YAML 格式，非法时抛出 HTTP 400 异常
     *
     * @param templateYaml 统一模板 YAML 字符串
     */
    private void validateTemplateYaml(String templateYaml) {
        try {
            schemaValidator.validateOrThrow(templateYaml);
        } catch (IllegalArgumentException e) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST,
                    AppTemplateExceptionEnum.TEMPLATE_SCHEMA_INVALID);
        }
    }
}
