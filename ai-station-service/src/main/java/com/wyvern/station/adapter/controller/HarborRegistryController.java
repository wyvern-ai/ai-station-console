package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.HarborRegistrySaveRequest;
import com.wyvern.station.adapter.vo.response.HarborRegistryResponse;
import com.wyvern.station.app.service.HarborRegistryService;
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

@Tag(name = "Harbor 镜像仓", description = "凭据设置 — Harbor")
@Validated
@RestController
@RequiredArgsConstructor
public class HarborRegistryController {

    private final HarborRegistryService harborRegistryService;

    @Operation(summary = "Harbor 列表")
    @GetMapping("/api/v1/harbor-registries")
    public ResponseEntity<List<HarborRegistryResponse>> list() {
        return ResponseEntity.ok(harborRegistryService.listAll());
    }

    @Operation(summary = "Harbor 详情")
    @GetMapping("/api/v1/harbor-registries/{id}")
    public ResponseEntity<HarborRegistryResponse> get(@PathVariable Long id) {
        return ResponseEntity.ok(harborRegistryService.getById(id));
    }

    @AuditLog(operation = "CREATE", targetType = "HarborRegistry")
    @Operation(summary = "新建 Harbor")
    @PostMapping("/api/v1/harbor-registries")
    public ResponseEntity<HarborRegistryResponse> create(@Valid @RequestBody HarborRegistrySaveRequest request) {
        return ResponseEntity.ok(harborRegistryService.create(request));
    }

    @AuditLog(operation = "UPDATE", targetType = "HarborRegistry")
    @Operation(summary = "更新 Harbor")
    @PutMapping("/api/v1/harbor-registries/{id}")
    public ResponseEntity<HarborRegistryResponse> update(@PathVariable Long id,
                                                         @Valid @RequestBody HarborRegistrySaveRequest request) {
        return ResponseEntity.ok(harborRegistryService.update(id, request));
    }

    @AuditLog(operation = "DELETE", targetType = "HarborRegistry")
    @Operation(summary = "删除 Harbor")
    @DeleteMapping("/api/v1/harbor-registries/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        harborRegistryService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
