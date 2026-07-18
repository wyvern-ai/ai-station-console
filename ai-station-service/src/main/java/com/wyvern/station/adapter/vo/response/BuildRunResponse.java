package com.wyvern.station.adapter.vo.response;

import com.wyvern.station.infrastructure.annotation.ResolveUserName;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
@Schema(name = "BuildRunResponse", description = "构建运行详情（含 K8s 状态与流水线阶段）")
public class BuildRunResponse {

    @Schema(description = "运行 ID")
    private Long id;

    @Schema(description = "所属流水线 ID")
    private Long pipelineId;

    @Schema(description = "运行序号")
    private Integer runNumber;

    @Schema(description = "Git 引用类型")
    private String gitRefType;

    @Schema(description = "分支/Tag 名")
    private String gitRefName;

    @Schema(description = "ZIP 原始文件名")
    private String zipOriginalFilename;

    @Schema(description = "镜像 tag")
    private String imageTag;

    @Schema(description = "完整镜像引用")
    private String fullImageReference;

    @Schema(description = "短 commit SHA")
    private String gitCommitShaShort;

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "状态展示名")
    private String statusDisplayName;

    @Schema(description = "K8s Job 名称")
    private String k8sJobName;

    @Schema(description = "K8s 命名空间")
    private String k8sNamespace;

    @Schema(description = "构建 Pod 名称")
    private String k8sPodName;

    @Schema(description = "构建流水线阶段")
    private List<ImageBuildPipelineStageResponse> pipelineStages;

    @Schema(description = "K8s Pod 阶段（Pending/Running/Succeeded/Failed），仅 RUNNING 状态时有值")
    private String podPhase;

    @Schema(description = "失败原因")
    private String failureMessage;

    @Schema(description = "开始时间")
    private Date startedAt;

    @Schema(description = "结束时间")
    private Date finishedAt;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "执行人 ID（来自 createdBy，由审计字段自动填充）")
    private String createdBy;

    @ResolveUserName(sourceField = "createdBy")
    @Schema(description = "执行人显示名称（由 UserNameResponseAdvice 自动注入，鉴权接入前回退为 userId）")
    private String createdName;
}
