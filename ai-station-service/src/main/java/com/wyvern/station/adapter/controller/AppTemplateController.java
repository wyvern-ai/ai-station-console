package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateCopyRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateFilter;
import com.wyvern.station.adapter.vo.request.AppTemplateUpdateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateMetaResponse;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.app.service.AppTemplateService;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 功能说明：应用模板管理接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "应用模板管理", description = "应用市场模板 CRUD、启用禁用、内置模板同步")
@Validated
@RestController
@RequiredArgsConstructor
public class AppTemplateController {

    private final AppTemplateService appTemplateService;

    /**
     * 功能说明：获取应用模板筛选元数据（状态 / 分类 / 类型枚举列表）
     *
     * @return 包含 statuses、categories、templateTypes 的元数据 VO
     */
    @Operation(summary = "获取应用模板筛选元数据")
    @GetMapping("/api/v1/app-templates/meta")
    public ResponseEntity<AppTemplateMetaResponse> getMeta() {
        return ResponseEntity.ok(appTemplateService.getMeta());
    }

    /**
     * 功能说明：根据 ID 获取应用模板详情
     *
     * @param id 模板 ID
     * @return 模板响应 VO
     */
    @Operation(summary = "获取应用模板详情", description = "根据主键 ID 查询模板完整信息")
    @GetMapping("/api/v1/app-templates/{id}")
    public ResponseEntity<AppTemplateResponse> getById(
            @Parameter(description = "模板 ID") @PathVariable Long id) {
        return ResponseEntity.ok(appTemplateService.getById(id));
    }

    /**
     * 功能说明：根据 templateKey 获取模板
     *
     * @param templateKey 模板标识
     * @return 模板响应 VO
     */
    @Operation(summary = "根据 templateKey 获取模板", description = "用于部署时获取模板 Schema")
    @GetMapping("/api/v1/app-templates/key/{templateKey}")
    public ResponseEntity<AppTemplateResponse> getByTemplateKey(
            @Parameter(description = "模板标识（小写字母、数字、连字符和下划线，长度 1-64）")
            @Pattern(regexp = "^[a-z0-9][a-z0-9_-]{0,63}$", message = "templateKey 只允许小写字母、数字、连字符和下划线，长度 1-64")
            @PathVariable String templateKey) {
        return ResponseEntity.ok(appTemplateService.getByTemplateKey(templateKey));
    }

    /**
     * 功能说明：分页查询应用模板列表
     *
     * @param page           页码，从 1 开始
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @param filter         过滤条件
     * @return 分页结果
     */
    @Operation(summary = "分页查询应用模板列表")
    @GetMapping("/api/v1/app-templates/page")
    public ResponseEntity<PageResponse<AppTemplateResponse>> getPage(
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @Max(200) @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "排序字段，仅允许字母/数字/下划线")
            @RequestParam(defaultValue = "created_at")
            @Pattern(regexp = "^[a-z][a-z0-9_]{0,62}$", message = "排序字段只允许小写字母、数字和下划线")
            String orderBy,
            @Parameter(description = "排序方向：asc/desc")
            @RequestParam(defaultValue = "desc")
            @Pattern(regexp = "^(asc|desc)$", message = "排序方向只允许 asc 或 desc")
            String orderDirection,
            @ParameterObject AppTemplateFilter filter) {
        return ResponseEntity.ok(appTemplateService.getPage(page, size, orderBy, orderDirection, filter));
    }

    /**
     * 功能说明：获取所有启用模板列表（应用市场展示）
     *
     * @return 启用的模板列表
     */
    @Operation(summary = "获取所有启用模板列表", description = "应用市场首页展示，只返回 active 状态模板")
    @GetMapping("/api/v1/app-templates/list/active")
    public ResponseEntity<List<AppTemplateResponse>> listActive() {
        return ResponseEntity.ok(appTemplateService.listActive());
    }

    /**
     * 功能说明：创建应用模板
     *
     * @param request 创建请求
     * @return 创建后的模板响应 VO
     */
    @AuditLog(operation = "CREATE", targetType = "AppTemplate")
    @Operation(summary = "创建应用模板")
    @PostMapping("/api/v1/app-templates")
    public ResponseEntity<AppTemplateResponse> create(@Valid @RequestBody AppTemplateCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appTemplateService.create(request));
    }

    /**
     * 功能说明：更新应用模板（局部更新，null 字段不覆盖）
     *
     * @param id      模板 ID
     * @param request 更新请求
     * @return 无返回体
     */
    @AuditLog(operation = "UPDATE", targetType = "AppTemplate")
    @Operation(summary = "更新应用模板", description = "局部更新，null 字段不覆盖")
    @PutMapping("/api/v1/app-templates/{id}")
    public ResponseEntity<Void> update(
            @Parameter(description = "模板 ID") @PathVariable Long id,
            @Valid @RequestBody AppTemplateUpdateRequest request) {
        appTemplateService.update(id, request);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：变更模板状态（启用/禁用）
     *
     * @param id     模板 ID
     * @param status 目标状态：active / inactive
     * @return 无返回体
     */
    @AuditLog(operation = "CHANGE_STATUS", targetType = "AppTemplate")
    @Operation(summary = "变更模板状态", description = "启用或禁用应用模板")
    @PatchMapping("/api/v1/app-templates/{id}/status")
    public ResponseEntity<Void> changeStatus(
            @Parameter(description = "模板 ID") @PathVariable Long id,
            @Parameter(description = "目标状态：active / inactive")
            @Pattern(regexp = "^(active|inactive)$", message = "状态只允许 active 或 inactive")
            @RequestParam String status) {
        appTemplateService.changeStatus(id, status);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：复制应用模板，基于已有模板快速生成新模板
     *
     * @param id      源模板 ID
     * @param request 复制请求（新 templateKey、名称、类型）
     * @return 复制后的新模板响应 VO
     */
    @AuditLog(operation = "COPY", targetType = "AppTemplate")
    @Operation(summary = "复制应用模板", description = "基于已有模板快速克隆，复制后可独立编辑")
    @PostMapping("/api/v1/app-templates/{id}/copy")
    public ResponseEntity<AppTemplateResponse> copy(
            @Parameter(description = "源模板 ID") @PathVariable Long id,
            @Valid @RequestBody AppTemplateCopyRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(appTemplateService.copy(id, request));
    }

    /**
     * 功能说明：删除应用模板
     *
     * @param id 模板 ID
     * @return 无返回体
     */
    @AuditLog(operation = "DELETE", targetType = "AppTemplate")
    @Operation(summary = "删除应用模板")
    @DeleteMapping("/api/v1/app-templates/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "模板 ID") @PathVariable Long id) {
        appTemplateService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

}
