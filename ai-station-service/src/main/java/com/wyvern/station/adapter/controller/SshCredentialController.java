package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.SshCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.SshCredentialResponse;
import com.wyvern.station.app.service.SshCredentialService;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 功能说明：SSH 主机凭据管理接口
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Tag(name = "SSH 主机凭据", description = "凭据设置 — SSH 主机")
@Validated
@RestController
@RequiredArgsConstructor
public class SshCredentialController {

    private final SshCredentialService sshCredentialService;

    @Operation(summary = "SSH 凭据列表（仅返回当前用户可见的）")
    @GetMapping("/api/v1/ssh-credentials")
    public ResponseEntity<List<SshCredentialResponse>> list() {
        return ResponseEntity.ok(sshCredentialService.listVisible());
    }

    @Operation(summary = "SSH 凭据详情")
    @GetMapping("/api/v1/ssh-credentials/{id}")
    public ResponseEntity<SshCredentialResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(sshCredentialService.getById(id));
    }

    @AuditLog(operation = "CREATE", targetType = "SshCredential")
    @Operation(summary = "新建 SSH 凭据")
    @PostMapping("/api/v1/ssh-credentials")
    public ResponseEntity<SshCredentialResponse> create(@Valid @RequestBody SshCredentialSaveRequest request) {
        return ResponseEntity.ok(sshCredentialService.create(request));
    }

    @AuditLog(operation = "UPDATE", targetType = "SshCredential")
    @Operation(summary = "更新 SSH 凭据")
    @PutMapping("/api/v1/ssh-credentials/{id}")
    public ResponseEntity<SshCredentialResponse> update(@PathVariable Long id,
                                                        @Valid @RequestBody SshCredentialSaveRequest request) {
        return ResponseEntity.ok(sshCredentialService.update(id, request));
    }

    @AuditLog(operation = "DELETE", targetType = "SshCredential")
    @Operation(summary = "删除 SSH 凭据（软删除）")
    @DeleteMapping("/api/v1/ssh-credentials/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        sshCredentialService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
