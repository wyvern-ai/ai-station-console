package com.wyvern.station.adapter.controller;

import com.wyvern.station.adapter.vo.request.BuildPipelineCreateRequest;
import com.wyvern.station.adapter.vo.request.BuildRunFilter;
import com.wyvern.station.adapter.vo.request.BuildRunTriggerRequest;
import com.wyvern.station.adapter.vo.request.PublicGitRefsRequest;
import com.wyvern.station.adapter.vo.response.BuildPipelineResponse;
import com.wyvern.station.adapter.vo.response.BuildRunResponse;
import com.wyvern.station.adapter.vo.response.BuildRunSummaryResponse;
import com.wyvern.station.adapter.vo.response.GitRefsResponse;
import com.wyvern.station.app.service.BuildPipelineService;
import com.wyvern.station.app.service.BuildRunService;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.infrastructure.annotation.AuditLog;
import com.wyvern.station.infrastructure.imagebuild.GitRefsLister;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * 功能说明：镜像构建接口（流水线配置 + 运行记录）
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Tag(name = "镜像构建", description = "构建流水线与构建运行")
@Validated
@RestController
@RequiredArgsConstructor
public class BuildPipelineController {

    private final BuildPipelineService buildPipelineService;
    private final BuildRunService buildRunService;
    private final GitRefsLister gitRefsLister;

    /**
     * 功能说明：分页查询构建流水线列表，每条附最近一次运行摘要
     *
     * @param page 页码（从 1 开始）
     * @param size 每页大小
     * @return 分页结果
     */
    @Operation(summary = "分页查询构建流水线")
    @GetMapping("/api/v1/build-pipelines")
    public ResponseEntity<PageResponse<BuildPipelineResponse>> page(
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(buildPipelineService.page(page, size));
    }

    /**
     * 功能说明：查询流水线详情（含最近一次运行摘要）
     *
     * @param id 流水线 ID
     * @return 流水线详情 VO
     */
    @Operation(summary = "查询流水线详情", description = "含最近一次运行摘要")
    @GetMapping("/api/v1/build-pipelines/{id}")
    public ResponseEntity<BuildPipelineResponse> getById(
            @Parameter(description = "流水线 ID") @PathVariable Long id) {
        return ResponseEntity.ok(buildPipelineService.getById(id));
    }

    /**
     * 功能说明：创建构建流水线（仅保存配置，不触发构建）
     *
     * @param request 创建请求
     * @return 创建后的流水线详情 VO
     */
    @AuditLog(operation = "BUILD_PIPELINE_CREATE", targetType = "BuildPipeline")
    @Operation(summary = "创建构建流水线", description = "仅保存配置，不触发构建")
    @PostMapping("/api/v1/build-pipelines")
    public ResponseEntity<BuildPipelineResponse> create(@Valid @RequestBody BuildPipelineCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildPipelineService.create(request));
    }

    /**
     * 功能说明：更新流水线配置（不影响已有运行记录）
     *
     * @param id      流水线 ID
     * @param request 更新请求
     * @return 无返回体
     */
    @AuditLog(operation = "BUILD_PIPELINE_UPDATE", targetType = "BuildPipeline")
    @Operation(summary = "更新流水线配置", description = "不影响已有运行记录")
    @PutMapping("/api/v1/build-pipelines/{id}")
    public ResponseEntity<Void> update(
            @Parameter(description = "流水线 ID") @PathVariable Long id,
            @Valid @RequestBody BuildPipelineCreateRequest request) {
        buildPipelineService.update(id, request);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：删除流水线及其所有运行记录（不可逆）
     *
     * @param id 流水线 ID
     * @return 无返回体
     */
    @AuditLog(operation = "BUILD_PIPELINE_DELETE", targetType = "BuildPipeline")
    @Operation(summary = "删除流水线及所有运行记录", description = "同时删除所有运行记录，不可逆")
    @DeleteMapping("/api/v1/build-pipelines/{id}")
    public ResponseEntity<Void> delete(
            @Parameter(description = "流水线 ID") @PathVariable Long id) {
        buildPipelineService.delete(id);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：分页查询所有成功的构建运行，按完成时间倒序，用于镜像选取弹窗
     * <p>只返回 status=SUCCEEDED 且 fullImageReference 不为空的记录，附带流水线名称。
     * 支持通过 {@link BuildRunFilter} 中的过滤参数缩小查询范围（如镜像路径模糊匹配）。</p>
     *
     * @param page   页码（从 1 开始）
     * @param size   每页大小
     * @param filter 过滤条件
     * @return 分页结果（含 pipelineName）
     */
    @Operation(summary = "查询所有成功构建（镜像选取用）", description = "跨流水线，按完成时间倒序，仅返回有镜像地址的成功记录，支持镜像路径过滤")
    @GetMapping("/api/v1/build-pipelines/runs/succeeded")
    public ResponseEntity<PageResponse<BuildRunSummaryResponse>> listSucceeded(
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @Max(100) @RequestParam(defaultValue = "30") int size,
            @ParameterObject BuildRunFilter filter) {
        return ResponseEntity.ok(buildRunService.pageSucceeded(page, size, filter));
    }

    /**
     * 功能说明：分页查询指定流水线的运行记录（按运行序号降序）
     *
     * @param pipelineId 流水线 ID
     * @param page       页码（从 1 开始）
     * @param size       每页大小
     * @return 分页结果
     */
    @Operation(summary = "分页查询流水线的运行记录")
    @GetMapping("/api/v1/build-pipelines/{pipelineId}/runs")
    public ResponseEntity<PageResponse<BuildRunResponse>> pageRuns(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @Parameter(description = "页码，从 1 开始") @Min(1) @RequestParam(defaultValue = "1") int page,
            @Parameter(description = "每页大小") @Min(1) @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(buildRunService.pageByPipeline(pipelineId, page, size));
    }

    /**
     * 功能说明：查询运行详情（若当前状态为 RUNNING 则实时同步 K8s 状态后返回）
     *
     * @param pipelineId 流水线 ID
     * @param runId      运行记录 ID
     * @return 运行详情 VO
     */
    @Operation(summary = "查询运行详情", description = "若当前状态为 RUNNING 则实时同步 K8s 状态后返回")
    @GetMapping("/api/v1/build-pipelines/{pipelineId}/runs/{runId}")
    public ResponseEntity<BuildRunResponse> getRun(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @Parameter(description = "运行记录 ID") @PathVariable Long runId) {
        return ResponseEntity.ok(buildRunService.getById(pipelineId, runId));
    }

    /**
     * 功能说明：触发 GIT 来源的构建运行
     *
     * @param pipelineId 流水线 ID
     * @param request    触发请求（可选，留空则使用流水线默认配置）
     * @return 构建运行 VO
     */
    @AuditLog(operation = "BUILD_RUN_TRIGGER", targetType = "BuildRun")
    @Operation(summary = "触发 GIT 来源的构建运行", description = "留空请求体则使用流水线配置的默认分支")
    @PostMapping("/api/v1/build-pipelines/{pipelineId}/runs/git")
    public ResponseEntity<BuildRunResponse> triggerGit(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @RequestBody(required = false) BuildRunTriggerRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildRunService.triggerGit(pipelineId, request));
    }

    /**
     * 功能说明：触发 ZIP 来源的构建运行（上传 ZIP 上下文）
     *
     * @param pipelineId 流水线 ID
     * @param imageTag   可选镜像 tag，留空则自动生成
     * @param file       ZIP 构建上下文文件
     * @return 构建运行 VO
     */
    @AuditLog(operation = "BUILD_RUN_TRIGGER", targetType = "BuildRun")
    @Operation(summary = "触发 ZIP 来源的构建运行", description = "上传 ZIP 文件作为构建上下文")
    @PostMapping(value = "/api/v1/build-pipelines/{pipelineId}/runs/zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BuildRunResponse> triggerZip(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @Parameter(description = "镜像 tag，留空则自动生成") @RequestParam(required = false) String imageTag,
            @RequestPart("file") MultipartFile file) {
        return ResponseEntity.status(HttpStatus.CREATED).body(buildRunService.triggerZip(pipelineId, imageTag, file));
    }

    /**
     * 功能说明：取消运行中的构建
     *
     * @param pipelineId 流水线 ID
     * @param runId      运行记录 ID
     * @return 无返回体
     */
    @AuditLog(operation = "BUILD_RUN_CANCEL", targetType = "BuildRun")
    @Operation(summary = "取消运行中的构建")
    @PostMapping("/api/v1/build-pipelines/{pipelineId}/runs/{runId}/cancel")
    public ResponseEntity<Void> cancelRun(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @Parameter(description = "运行记录 ID") @PathVariable Long runId) {
        buildRunService.cancel(pipelineId, runId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：删除单条运行记录（运行中不可删除）
     *
     * @param pipelineId 流水线 ID
     * @param runId      运行记录 ID
     * @return 无返回体
     */
    @AuditLog(operation = "BUILD_RUN_DELETE", targetType = "BuildRun")
    @Operation(summary = "删除运行记录", description = "运行中的任务不可删除，请先取消")
    @DeleteMapping("/api/v1/build-pipelines/{pipelineId}/runs/{runId}")
    public ResponseEntity<Void> deleteRun(
            @Parameter(description = "流水线 ID") @PathVariable Long pipelineId,
            @Parameter(description = "运行记录 ID") @PathVariable Long runId) {
        buildRunService.delete(pipelineId, runId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 功能说明：按公开 HTTPS 地址列出远程分支与 Tag
     *
     * @param request 包含公开 Git 地址的请求
     * @return 分支与 Tag 列表
     */
    @Operation(summary = "按公开 HTTPS 地址列出分支与 Tag")
    @PostMapping("/api/v1/image-builds/git-public-refs")
    public ResponseEntity<GitRefsResponse> listPublicGitRefs(@Valid @RequestBody PublicGitRefsRequest request) {
        GitRefsLister.GitRefsResult r = gitRefsLister.listRefsPublicHttps(request.getGitUrl());
        GitRefsResponse resp = new GitRefsResponse();
        resp.setBranches(r.branches());
        resp.setTags(r.tags());
        return ResponseEntity.ok(resp);
    }

    /**
     * 功能说明：下载 ZIP 构建上下文（供集群内 Kaniko init 容器调用）
     * <p>凭 token 识别任务，无用户鉴权，仅限集群内访问。</p>
     *
     * @param token 上下文下载令牌
     * @return ZIP 文件资源
     */
    @Operation(summary = "下载 ZIP 构建上下文（集群内）",
               description = "供 Kaniko init 容器调用，凭 token 鉴别任务，无用户鉴权")
    @GetMapping(value = "/api/v1/image-builds/context/{token}", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    public ResponseEntity<Resource> downloadContext(
            @Parameter(description = "上下文下载令牌") @PathVariable String token) {
        Resource body = buildRunService.loadContextZip(token);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"context.zip\"")
                .body(body);
    }
}
