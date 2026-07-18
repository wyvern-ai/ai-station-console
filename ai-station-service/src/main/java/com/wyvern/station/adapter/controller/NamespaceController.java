package com.wyvern.station.adapter.controller;

import com.wyvern.station.app.service.NamespaceService;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：K8s 命名空间管理接口
 *
 * <p>提供集群命名空间的列表查询、创建与删除，系统保留命名空间（default / kube-*）禁止删除。</p>
 *
 * @author wyvern
 * @since 2026-04-02
 * @version 1.0
 */
@Tag(name = "命名空间管理", description = "K8s 命名空间的查询、创建与删除")
@Validated
@RestController
@RequiredArgsConstructor
public class NamespaceController {

    private final NamespaceService namespaceService;

    /**
     * 功能说明：列出集群中所有命名空间
     *
     * @return 命名空间简要信息列表（名称、状态、创建时间）
     */
    @Operation(summary = "列出所有命名空间", description = "返回集群中所有命名空间的名称、状态和创建时间")
    @GetMapping("/api/v1/namespaces")
    public ResponseEntity<List<Map<String, Object>>> listNamespaces() {
        return ResponseEntity.ok(namespaceService.listNamespaces());
    }

    /**
     * 功能说明：创建命名空间（若已存在则忽略）
     *
     * @param name 命名空间名称，须符合 RFC 1123 DNS Label 规范，长度 1-63
     * @return 操作结果
     */
    @AuditLog(operation = "CREATE", targetType = "Namespace")
    @Operation(summary = "创建命名空间", description = "若已存在则忽略，创建时自动打上 managed-by=ai-station 标签")
    @PostMapping("/api/v1/namespaces")
    public ResponseEntity<Map<String, String>> createNamespace(
            @Parameter(description = "命名空间名称，须符合 RFC 1123 DNS Label 规范")
            @NotBlank
            @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$",
                     message = "命名空间名称格式不合法，须符合 RFC 1123 DNS Label 规范（小写字母、数字、连字符，不得以连字符开头或结尾）")
            @Size(max = 63)
            @RequestParam String name) {
        namespaceService.createNamespace(name);
        return ResponseEntity.ok(Map.of("message", "命名空间 " + name + " 创建成功（若已存在则已忽略）"));
    }

    /**
     * 功能说明：更新命名空间标签（全量替换）
     *
     * @param name   命名空间名称
     * @param labels 新标签 Map（body 为空 JSON 对象 {} 时清空所有标签）
     * @return 操作结果
     */
    @AuditLog(operation = "UPDATE_LABELS", targetType = "Namespace")
    @Operation(summary = "更新命名空间标签", description = "全量替换命名空间的 Labels，传入空对象 {} 则清空所有标签")
    @PatchMapping("/api/v1/namespaces/{name}/labels")
    public ResponseEntity<Map<String, String>> updateLabels(
            @Parameter(description = "命名空间名称") @NotBlank @PathVariable String name,
            @RequestBody(required = false) Map<String, String> labels) {
        namespaceService.updateNamespaceLabels(name, labels);
        return ResponseEntity.ok(Map.of("message", "命名空间 " + name + " 标签已更新"));
    }

    /**
     * 功能说明：删除命名空间
     *
     * <p>系统保留命名空间（default / kube-system / kube-public / kube-node-lease）禁止删除。</p>
     *
     * @param name 命名空间名称
     * @return 操作结果
     */
    @AuditLog(operation = "DELETE", targetType = "Namespace")
    @Operation(summary = "删除命名空间", description = "系统保留命名空间（default / kube-*）不可删除")
    @DeleteMapping("/api/v1/namespaces/{name}")
    public ResponseEntity<Map<String, String>> deleteNamespace(
            @Parameter(description = "命名空间名称")
            @NotBlank
            @PathVariable String name) {
        namespaceService.deleteNamespace(name);
        return ResponseEntity.ok(Map.of("message", "命名空间 " + name + " 删除成功"));
    }
}
