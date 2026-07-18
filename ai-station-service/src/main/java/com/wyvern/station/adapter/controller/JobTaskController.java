package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.JobTaskRunRequest;
import com.wyvern.station.adapter.vo.response.JobExecutionResponse;
import com.wyvern.station.adapter.vo.response.JobTaskDetailResponse;
import com.wyvern.station.adapter.vo.response.JobTaskResponse;
import com.wyvern.station.app.service.JobTaskService;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.annotation.AuditLog;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：Job 任务管理接口
 *
 * <p>Job 任务分两阶段：<br>
 * 1. 发布（注册）：POST /api/v1/job-tasks —— 存配置到 DB，不提交 k3s<br>
 * 2. 触发执行：POST /api/v1/job-tasks/{id}/executions —— 由外部业务服务按需调用，
 *    生成带唯一后缀的 k3s Job 并记录执行历史</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Tag(name = "Job 任务", description = "Job 任务发布、触发执行、执行记录查询")
@Validated
@RestController
@RequiredArgsConstructor
public class JobTaskController {

    private final JobTaskService jobTaskService;

    @AuditLog(operation = "PUBLISH", targetType = "JobTask")
    @Operation(summary = "发布 Job 任务", description = "将 Job 模板配置注册到系统，不向 k3s 提交任何资源。" +
            "发布成功后，其他服务可通过触发接口按需拉起 Job Pod。")
    @PostMapping("/api/v1/job-tasks")
    public ResponseEntity<JobTaskDetailResponse> publish(@Valid @RequestBody DeploymentCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobTaskService.publish(request));
    }

    @AuditLog(operation = "RUN", targetType = "JobTask")
    @Operation(summary = "触发 Job 任务执行",
            description = "向 k3s 提交 Job 对象，每次触发使用带唯一后缀的名称，并创建独立的执行记录。" +
                    "此接口供其他业务服务在需要时调用，Body 仅需传入本次执行的业务输入参数（可选）。")
    @PostMapping("/api/v1/job-tasks/{id}/executions")
    public ResponseEntity<JobExecutionResponse> run(
            @Parameter(description = "Job 任务 ID") @PathVariable Long id,
            @RequestBody(required = false) JobTaskRunRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(jobTaskService.run(id, request));
    }

    @Operation(summary = "分页查询 Job 任务列表")
    @GetMapping("/api/v1/job-tasks/page")
    public ResponseEntity<PageResponse<JobTaskResponse>> getPage(
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @Max(200) @RequestParam(defaultValue = "20") int size,
            @Parameter(description = "实例名模糊匹配") @RequestParam(required = false) String instanceNameLike) {
        return ResponseEntity.ok(jobTaskService.getPage(page, size, instanceNameLike));
    }

    @Operation(summary = "获取 Job 任务详情",
            description = "包含配置快照、触发接口路径（triggerApiPath）、可传参数 Schema（paramSchema）和最近 10 条执行记录")
    @GetMapping("/api/v1/job-tasks/{id}")
    public ResponseEntity<JobTaskDetailResponse> getById(
            @Parameter(description = "Job 任务 ID") @PathVariable Long id) {
        return ResponseEntity.ok(jobTaskService.getById(id));
    }

    @Operation(summary = "查询 Job 任务所有执行记录", description = "按创建时间倒序返回全量执行记录")
    @GetMapping("/api/v1/job-tasks/{id}/executions")
    public ResponseEntity<List<JobExecutionResponse>> listExecutions(
            @Parameter(description = "Job 任务 ID") @PathVariable Long id) {
        return ResponseEntity.ok(jobTaskService.listExecutions(id));
    }

    @Operation(summary = "同步执行记录状态", description = "从 k3s 查询 Job 最新状态并更新执行记录")
    @PostMapping("/api/v1/job-tasks/executions/{executionId}/sync")
    public ResponseEntity<Map<String, String>> syncExecutionStatus(
            @Parameter(description = "执行记录 ID") @PathVariable Long executionId) {
        return ResponseEntity.ok(Map.of("status", jobTaskService.syncExecutionStatus(executionId)));
    }

    @AuditLog(operation = "DELETE", targetType = "JobTask")
    @Operation(summary = "删除 Job 任务定义", description = "仅删除 DB 记录，不清理 k3s 中已执行的 Job 对象")
    @DeleteMapping("/api/v1/job-tasks/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "Job 任务 ID") @PathVariable Long id) {
        jobTaskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
