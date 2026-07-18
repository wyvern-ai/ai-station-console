package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.DeploymentFilter;
import com.wyvern.station.adapter.vo.response.DeploymentDetailResponse;
import com.wyvern.station.adapter.vo.response.DeploymentMetaResponse;
import com.wyvern.station.adapter.vo.response.DeploymentResponse;
import com.wyvern.station.adapter.vo.response.K8sEventResponse;
import com.wyvern.station.app.service.DeploymentService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：部署管理接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Tag(name = "部署管理", description = "应用实例部署、删除、重启、扩缩容、状态同步")
@Validated
@RestController
@RequiredArgsConstructor
public class DeploymentController {

    private final DeploymentService deploymentService;

    /**
     * 功能说明：获取部署管理筛选元数据（部署状态枚举列表）
     *
     * @return 包含 statuses 的元数据 VO
     */
    @Operation(summary = "获取部署管理筛选元数据")
    @GetMapping("/api/v1/deployments/meta")
    public ResponseEntity<DeploymentMetaResponse> getMeta() {
        return ResponseEntity.ok(deploymentService.getMeta());
    }

    /**
     * 功能说明：根据 ID 获取部署详情
     *
     * @param id 部署 ID
     * @return 部署详情 VO
     */
    @Operation(summary = "获取部署详情", description = "包含配置快照和 K8s 资源清单")
    @GetMapping("/api/v1/deployments/{id}")
    public ResponseEntity<DeploymentDetailResponse> getById(
            @Parameter(description = "部署 ID") @PathVariable Long id) {
        return ResponseEntity.ok(deploymentService.getById(id));
    }

    /**
     * 功能说明：分页查询部署列表
     *
     * @param page           页码
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @param filter         过滤条件
     * @return 分页结果
     */
    @Operation(summary = "分页查询部署列表")
    @GetMapping("/api/v1/deployments/page")
    public ResponseEntity<PageResponse<DeploymentResponse>> getPage(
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
            @ParameterObject DeploymentFilter filter) {
        return ResponseEntity.ok(deploymentService.getPage(page, size, orderBy, orderDirection, filter));
    }

    /**
     * 功能说明：部署应用实例
     *
     * @param request 部署请求
     * @return 部署详情 VO
     */
    @AuditLog(operation = "DEPLOY", targetType = "Deployment")
    @Operation(summary = "部署应用实例", description = "根据模板和配置生成 K8s 资源并创建")
    @PostMapping("/api/v1/deployments")
    public ResponseEntity<DeploymentDetailResponse> deploy(@Valid @RequestBody DeploymentCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(deploymentService.deploy(request));
    }

    /**
     * 功能说明：删除部署实例（同时清理 K8s 资源）
     *
     * @param id 部署 ID
     * @return 无返回体
     */
    @AuditLog(operation = "DELETE", targetType = "Deployment")
    @Operation(summary = "删除部署实例", description = "同时删除 K8s 中对应的资源")
    @DeleteMapping("/api/v1/deployments/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "部署 ID") @PathVariable Long id) {
        deploymentService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：重启部署实例（滚动重启）
     *
     * @param id 部署 ID
     * @return 无返回体
     */
    @AuditLog(operation = "RESTART", targetType = "Deployment")
    @Operation(summary = "重启部署实例（滚动重启）")
    @PostMapping("/api/v1/deployments/{id}/restart")
    public ResponseEntity<Void> restart(
            @Parameter(description = "部署 ID") @PathVariable Long id) {
        deploymentService.restart(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：调整副本数
     *
     * @param id       部署 ID
     * @param replicas 目标副本数（1-10）
     * @return 无返回体
     */
    @AuditLog(operation = "SCALE", targetType = "Deployment")
    @Operation(summary = "调整副本数")
    @PostMapping("/api/v1/deployments/{id}/scale")
    public ResponseEntity<Void> scale(
            @Parameter(description = "部署 ID") @PathVariable Long id,
            @Parameter(description = "目标副本数，1-10")
            @RequestParam @Min(1) @Max(10) int replicas) {
        deploymentService.scale(id, replicas);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：同步部署实例状态
     *
     * @param id 部署 ID
     * @return 最新状态字符串
     */
    @Operation(summary = "同步部署实例状态", description = "从 K8s 拉取最新状态并更新数据库")
    @PostMapping("/api/v1/deployments/{id}/sync-status")
    public ResponseEntity<Map<String, String>> syncStatus(
            @Parameter(description = "部署 ID") @PathVariable Long id) {
        return ResponseEntity.ok(Map.of("status", deploymentService.syncStatus(id)));
    }

    /**
     * 功能说明：查询指定部署实例的 K8s 事件列表
     *
     * @param id 部署 ID
     * @return 事件列表（按时间降序）
     */
    @Operation(summary = "查询部署实例 K8s 事件", description = "返回与该实例相关的 K8s 事件，按时间降序排列")
    @GetMapping("/api/v1/deployments/{id}/events")
    public ResponseEntity<List<K8sEventResponse>> listEvents(
            @Parameter(description = "部署 ID") @PathVariable Long id) {
        return ResponseEntity.ok(deploymentService.listEvents(id));
    }

    /**
     * 功能说明：预览部署将生成的 K8s YAML（不实际部署）
     *
     * @param request 部署请求参数
     * @return 每个 K8s 资源对应的 YAML 字符串列表
     */
    @Operation(summary = "预览部署 YAML", description = "根据模板和配置生成 K8s 资源 YAML，不实际部署")
    @PostMapping("/api/v1/deployments/preview")
    public ResponseEntity<List<String>> preview(@Valid @RequestBody DeploymentCreateRequest request) {
        return ResponseEntity.ok(deploymentService.previewYaml(request));
    }

    /**
     * 功能说明：重新应用部署配置（更新 K8s 资源）
     *
     * @param id      部署 ID
     * @param request 新的部署配置参数
     * @return 无返回体
     */
    @AuditLog(operation = "UPDATE_CONFIG", targetType = "Deployment")
    @Operation(summary = "更新部署配置", description = "用新参数重新生成并 apply K8s 资源，不重建实例")
    @PutMapping("/api/v1/deployments/{id}/config")
    public ResponseEntity<Void> applyConfig(
            @Parameter(description = "部署 ID") @PathVariable Long id,
            @Valid @RequestBody DeploymentCreateRequest request) {
        deploymentService.applyConfig(id, request);
        return ResponseEntity.noContent().build();
    }

    @AuditLog(operation = "APPLY_RAW_YAML", targetType = "Deployment")
    @Operation(summary = "直接应用 YAML", description = "将用户编辑的原始 YAML 直接 apply 到 K8s，不经过模板渲染")
    @PutMapping("/api/v1/deployments/{id}/raw-yaml")
    public ResponseEntity<Void> applyRawYaml(
            @Parameter(description = "部署 ID") @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        deploymentService.applyRawYaml(id, body.get("yaml"));
        return ResponseEntity.noContent().build();
    }
}
