package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.request.AlertRuleUpdateRequest;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertMetaResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.app.service.AlertService;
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
 * 功能说明：告警管理接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "告警管理", description = "告警规则 CRUD 和告警事件查询、手动恢复")
@Validated
@RestController
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;

    /**
     * 功能说明：获取告警模块筛选元数据（告警级别 & 规则类型枚举列表）
     *
     * @return 包含 levels 和 ruleTypes 的元数据 VO
     */
    @Operation(summary = "获取告警模块筛选元数据")
    @GetMapping("/api/v1/alerts/meta")
    public ResponseEntity<AlertMetaResponse> getMeta() {
        return ResponseEntity.ok(alertService.getMeta());
    }

    /**
     * 功能说明：分页查询告警规则列表
     *
     * @param page           页码
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @return 分页结果
     */
    @Operation(summary = "分页查询告警规则列表")
    @GetMapping("/api/v1/alerts/rules/page")
    public ResponseEntity<PageResponse<AlertRuleResponse>> getRulesPage(
            @Min(1) @RequestParam(defaultValue = "1") int page,
            @Min(1) @Max(200) @RequestParam(defaultValue = "20") int size,
            @Pattern(regexp = "^[a-z][a-z0-9_]{0,62}$", message = "排序字段只允许小写字母、数字和下划线")
            @RequestParam(defaultValue = "created_at") String orderBy,
            @Pattern(regexp = "^(asc|desc)$", message = "排序方向只允许 asc 或 desc")
            @RequestParam(defaultValue = "asc") String orderDirection) {
        return ResponseEntity.ok(alertService.getRulesPage(page, size, orderBy, orderDirection));
    }

    /**
     * 功能说明：根据 ID 获取告警规则详情
     *
     * @param id 规则 ID
     * @return 告警规则 VO
     */
    @Operation(summary = "获取告警规则详情")
    @GetMapping("/api/v1/alerts/rules/{id}")
    public ResponseEntity<AlertRuleResponse> getRuleById(
            @Parameter(description = "规则 ID") @PathVariable Long id) {
        return ResponseEntity.ok(alertService.getRuleById(id));
    }

    /**
     * 功能说明：创建告警规则
     *
     * @param request 创建请求
     * @return 创建后的规则 VO
     */
    @AuditLog(operation = "CREATE", targetType = "AlertRule")
    @Operation(summary = "创建告警规则")
    @PostMapping("/api/v1/alerts/rules")
    public ResponseEntity<AlertRuleResponse> createRule(@Valid @RequestBody AlertRuleCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alertService.createRule(request));
    }

    /**
     * 功能说明：更新告警规则（规则类型不可修改）
     *
     * @param id      规则 ID
     * @param request 更新请求
     * @return 更新后的规则 VO
     */
    @AuditLog(operation = "UPDATE", targetType = "AlertRule")
    @Operation(summary = "更新告警规则", description = "可修改名称、级别、阈值、持续秒数、描述；规则类型不可修改")
    @PutMapping("/api/v1/alerts/rules/{id}")
    public ResponseEntity<AlertRuleResponse> updateRule(
            @Parameter(description = "规则 ID") @PathVariable Long id,
            @Valid @RequestBody AlertRuleUpdateRequest request) {
        return ResponseEntity.ok(alertService.updateRule(id, request));
    }

    /**
     * 功能说明：切换告警规则启用/禁用状态
     *
     * @param id      规则 ID
     * @param enabled 是否启用
     * @return 无返回体
     */
    @AuditLog(operation = "TOGGLE", targetType = "AlertRule")
    @Operation(summary = "切换告警规则启用状态")
    @PatchMapping("/api/v1/alerts/rules/{id}/toggle")
    public ResponseEntity<Void> toggleRule(
            @Parameter(description = "规则 ID") @PathVariable Long id,
            @Parameter(description = "是否启用") @RequestParam boolean enabled) {
        alertService.toggleRule(id, enabled);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：删除告警规则
     *
     * @param id 规则 ID
     * @return 无返回体
     */
    @AuditLog(operation = "DELETE", targetType = "AlertRule")
    @Operation(summary = "删除告警规则")
    @DeleteMapping("/api/v1/alerts/rules/{id}")
    public ResponseEntity<Void> deleteRule(
            @Parameter(description = "规则 ID") @PathVariable Long id) {
        alertService.deleteRule(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：分页查询告警事件列表
     *
     * @param page           页码
     * @param size           每页大小
     * @param status         状态过滤：firing/resolved，不传则查全部
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @return 分页结果
     */
    @Operation(summary = "分页查询告警事件列表")
    @GetMapping("/api/v1/alerts/events/page")
    public ResponseEntity<PageResponse<AlertEventResponse>> getEventsPage(
            @Min(1) @RequestParam(defaultValue = "1") int page,
            @Min(1) @Max(200) @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "状态过滤：firing/resolved")
            @Pattern(regexp = "^(firing|resolved)$", message = "状态只允许 firing 或 resolved")
            @RequestParam(required = false) String status,
            @Pattern(regexp = "^[a-z][a-z0-9_]{0,62}$", message = "排序字段只允许小写字母、数字和下划线")
            @RequestParam(defaultValue = "fired_at") String orderBy,
            @Pattern(regexp = "^(asc|desc)$", message = "排序方向只允许 asc 或 desc")
            @RequestParam(defaultValue = "desc") String orderDirection) {
        return ResponseEntity.ok(alertService.getEventsPage(page, size, status, orderBy, orderDirection));
    }

    /**
     * 功能说明：查询所有活跃告警事件
     *
     * @return 活跃告警列表
     */
    @Operation(summary = "查询所有活跃告警事件（firing 状态）")
    @GetMapping("/api/v1/alerts/events/firing")
    public ResponseEntity<List<AlertEventResponse>> listFiringEvents() {
        return ResponseEntity.ok(alertService.listFiringEvents());
    }

    /**
     * 功能说明：手动恢复告警事件
     *
     * @param id 事件 ID
     * @return 无返回体
     */
    @AuditLog(operation = "RESOLVE", targetType = "AlertEvent")
    @Operation(summary = "手动恢复告警事件", description = "将 firing 状态的事件标记为 resolved")
    @PostMapping("/api/v1/alerts/events/{id}/resolve")
    public ResponseEntity<Void> resolveEvent(
            @Parameter(description = "事件 ID") @PathVariable Long id) {
        alertService.resolveEvent(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：批量手动恢复告警事件
     *
     * @param ids 事件 ID 列表
     * @return 无返回体
     */
    @AuditLog(operation = "BATCH_RESOLVE", targetType = "AlertEvent")
    @Operation(summary = "批量手动恢复告警事件", description = "将指定 ID 列表中 firing 状态的事件批量标记为 resolved")
    @PostMapping("/api/v1/alerts/events/batch-resolve")
    public ResponseEntity<Void> batchResolveEvents(
            @Parameter(description = "事件 ID 列表") @RequestBody List<Long> ids) {
        alertService.batchResolveEvents(ids);
        return ResponseEntity.noContent().build();
    }
}
