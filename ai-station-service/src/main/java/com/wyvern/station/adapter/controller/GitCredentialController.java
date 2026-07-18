package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.GitCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.GitCredentialResponse;
import com.wyvern.station.adapter.vo.response.GitRefsResponse;
import com.wyvern.station.app.service.GitCredentialService;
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

@Tag(name = "Git 仓库凭据", description = "凭据设置 — Git")
@Validated
@RestController
@RequiredArgsConstructor
public class GitCredentialController {

    private final GitCredentialService gitCredentialService;

    @Operation(summary = "Git 凭据列表")
    @GetMapping("/api/v1/git-credentials")
    public ResponseEntity<List<GitCredentialResponse>> list() {
        return ResponseEntity.ok(gitCredentialService.listAll());
    }

    @Operation(summary = "Git 凭据详情")
    @GetMapping("/api/v1/git-credentials/{id}")
    public ResponseEntity<GitCredentialResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(gitCredentialService.getById(id));
    }

    @Operation(summary = "列出远程分支与 Tag")
    @GetMapping("/api/v1/git-credentials/{id}/refs")
    public ResponseEntity<GitRefsResponse> refs(@PathVariable Long id) {
        return ResponseEntity.ok(gitCredentialService.listRefs(id));
    }

    @AuditLog(operation = "CREATE", targetType = "GitRepositoryCredential")
    @Operation(summary = "新建 Git 凭据")
    @PostMapping("/api/v1/git-credentials")
    public ResponseEntity<GitCredentialResponse> create(@Valid @RequestBody GitCredentialSaveRequest request) {
        return ResponseEntity.ok(gitCredentialService.create(request));
    }

    @AuditLog(operation = "UPDATE", targetType = "GitRepositoryCredential")
    @Operation(summary = "更新 Git 凭据")
    @PutMapping("/api/v1/git-credentials/{id}")
    public ResponseEntity<GitCredentialResponse> update(@PathVariable Long id,
                                                        @Valid @RequestBody GitCredentialSaveRequest request) {
        return ResponseEntity.ok(gitCredentialService.update(id, request));
    }

    @AuditLog(operation = "DELETE", targetType = "GitRepositoryCredential")
    @Operation(summary = "删除 Git 凭据")
    @DeleteMapping("/api/v1/git-credentials/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        gitCredentialService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
