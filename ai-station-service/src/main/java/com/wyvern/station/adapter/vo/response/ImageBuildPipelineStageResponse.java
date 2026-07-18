package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：镜像构建流水线阶段响应 VO，与 Kaniko Job 的 init / 主容器对应，供控制台步骤条与按阶段查看 Pod 日志。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Data
@Schema(name = "ImageBuildPipelineStageResponse", description = "镜像构建流水线阶段状态")
public class ImageBuildPipelineStageResponse {

    @Schema(description = "阶段标识：checkout / dockerfile / build / finish", example = "checkout")
    private String stageKey;

    @Schema(description = "阶段标题（中文）", example = "检出代码")
    private String title;

    @Schema(description = "阶段状态：PENDING、RUNNING、SUCCEEDED、FAILED、CANCELLED；"
            + "按需出现的阶段（如内联 Dockerfile）无 SKIPPED 语义",
            example = "RUNNING")
    private String status;

    @Schema(description = "对应 Pod 容器名，前端可据此调用工作负载 Pod 日志流接口；完成阶段为 null",
            example = "git-clone")
    private String containerName;

    @Schema(description = "是否可查看该阶段容器日志（存在 containerName 且任务仍关联集群 Pod 时多为 true）")
    private Boolean loggable;
}
