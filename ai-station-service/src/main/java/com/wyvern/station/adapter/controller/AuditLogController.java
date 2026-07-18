package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.AuditLogFilter;
import com.wyvern.station.adapter.vo.response.AuditLogMetaResponse;
import com.wyvern.station.adapter.vo.response.AuditLogResponse;
import com.wyvern.station.app.service.AuditLogService;
import com.wyvern.station.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 功能说明：操作审计日志接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "审计日志", description = "查询系统操作审计记录")
@Validated
@RestController
@RequiredArgsConstructor
public class AuditLogController {

    private final AuditLogService auditLogService;

    /**
     * 功能说明：获取审计日志筛选元数据（操作对象类型 & 操作类型列表）
     *
     * <p>前端筛选下拉选项通过此接口动态加载，确保显示名称与后端枚举保持一致，无需前端硬编码映射。</p>
     *
     * @return 包含 targetTypes 和 operations 的元数据 VO
     */
    @Operation(summary = "获取审计日志筛选元数据")
    @GetMapping("/api/v1/audit-logs/meta")
    public ResponseEntity<AuditLogMetaResponse> getMeta() {
        return ResponseEntity.ok(auditLogService.getMeta());
    }

    /**
     * 功能说明：分页查询审计日志
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @param filter         过滤条件
     * @return 分页结果
     */
    @Operation(summary = "分页查询审计日志")
    @GetMapping("/api/v1/audit-logs/page")
    public ResponseEntity<PageResponse<AuditLogResponse>> getPage(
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
            @Valid @ParameterObject AuditLogFilter filter) {
        return ResponseEntity.ok(auditLogService.getPage(page, size, filter, orderBy, orderDirection));
    }
}
