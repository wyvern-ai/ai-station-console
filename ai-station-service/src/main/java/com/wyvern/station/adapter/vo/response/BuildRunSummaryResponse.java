package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

@Data
@Schema(name = "BuildRunSummaryResponse", description = "构建运行摘要（嵌入流水线列表或详情）")
public class BuildRunSummaryResponse {

    @Schema(description = "运行 ID")
    private Long id;

    @Schema(description = "运行序号（同流水线内从 1 起递增）")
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

    @Schema(description = "状态码")
    private String status;

    @Schema(description = "状态展示名")
    private String statusDisplayName;

    @Schema(description = "失败原因")
    private String failureMessage;

    @Schema(description = "开始时间")
    private Date startedAt;

    @Schema(description = "结束时间")
    private Date finishedAt;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "流水线阶段列表（与运行详情页保持一致，由 Service 层填充）")
    private List<ImageBuildPipelineStageResponse> pipelineStages;

    @Schema(description = "K8s Pod 阶段（Pending/Running/Succeeded/Failed），仅 RUNNING 状态时有值")
    private String podPhase;

    @Schema(description = "所属流水线名称（查询成功运行列表时填充）")
    private String pipelineName;
}
