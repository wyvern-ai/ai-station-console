package com.wyvern.demo.adapter.controller;

import com.wyvern.demo.adapter.vo.request.TaskCreateRequest;
import com.wyvern.demo.adapter.vo.request.TaskUpdateRequest;
import com.wyvern.demo.adapter.vo.response.TaskResponse;
import com.wyvern.demo.app.service.TaskService;
import com.wyvern.demo.common.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * 功能说明：任务管理 REST API
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Tag(name = "任务管理", description = "任务的增删改查与状态流转")
@Validated
@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/tasks")
public class TaskController {

    private final TaskService taskService;

    @Operation(summary = "分页查询任务列表")
    @GetMapping
    public ResponseEntity<PageResponse<TaskResponse>> getPage(
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @Max(100) @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "状态筛选：PENDING / IN_PROGRESS / DONE")
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(taskService.getPage(page, size, status));
    }

    @Operation(summary = "根据 ID 查询任务")
    @GetMapping("/{id}")
    public ResponseEntity<TaskResponse> getById(
            @Parameter(description = "任务 ID") @PathVariable Long id) {
        return ResponseEntity.ok(taskService.getById(id));
    }

    @Operation(summary = "创建任务")
    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(taskService.create(request));
    }

    @Operation(summary = "更新任务（部分更新，null 字段不覆盖）")
    @PutMapping("/{id}")
    public ResponseEntity<TaskResponse> update(
            @Parameter(description = "任务 ID") @PathVariable Long id,
            @Valid @RequestBody TaskUpdateRequest request) {
        return ResponseEntity.ok(taskService.update(id, request));
    }

    @Operation(summary = "删除任务")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "任务 ID") @PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
