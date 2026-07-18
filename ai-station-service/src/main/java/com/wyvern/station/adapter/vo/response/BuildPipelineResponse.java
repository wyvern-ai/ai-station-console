package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

@Data
@Schema(name = "BuildPipelineResponse", description = "构建流水线详情（含最近一次运行摘要）")
public class BuildPipelineResponse {

    @Schema(description = "流水线 ID")
    private Long id;

    @Schema(description = "流水线名称")
    private String name;

    @Schema(description = "来源类型：GIT 或 ZIP")
    private String sourceType;

    @Schema(description = "已保存 Git 凭据 ID")
    private Long gitCredentialId;

    @Schema(description = "公开 HTTPS 克隆地址")
    private String publicGitUrl;

    @Schema(description = "推送目标 Harbor ID")
    private Long harborRegistryId;

    @Schema(description = "Harbor 名称（冗余展示）")
    private String harborName;

    @Schema(description = "Harbor 仓库地址（冗余展示）")
    private String harborAddress;

    @Schema(description = "用户配置的 repository path")
    private String userRepositoryPath;

    @Schema(description = "默认 Git 引用类型")
    private String defaultGitRefType;

    @Schema(description = "默认 Git 分支/Tag 名")
    private String defaultGitRefName;

    @Schema(description = "Dockerfile 路径")
    private String dockerfilePath;

    @Schema(description = "内联 Dockerfile（有则为「在线编辑」模式）", accessMode = Schema.AccessMode.READ_ONLY)
    private String dockerfileContent;

    @Schema(description = "build-arg JSON 字符串")
    private String buildArgsJson;

    @Schema(description = "总运行次数")
    private int totalRuns;

    @Schema(description = "最近一次运行摘要（可为 null）")
    private BuildRunSummaryResponse latestRun;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
