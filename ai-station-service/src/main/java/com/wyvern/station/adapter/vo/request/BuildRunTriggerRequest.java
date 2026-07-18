package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：触发构建运行请求（GIT 来源）
 * <p>各参数均为可选，留空则回退到流水线配置的默认值。</p>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Data
@Schema(name = "BuildRunTriggerRequest", description = "触发 GIT 来源的构建运行")
public class BuildRunTriggerRequest {

    @Schema(description = "本次运行使用的 Git 引用类型（branch / tag）；留空使用流水线默认值",
            allowableValues = {"branch", "tag"})
    private String gitRefType;

    @Size(max = 512)
    @Schema(description = "本次运行使用的分支/Tag 名；留空使用流水线默认值", example = "main")
    private String gitRefName;

    @Size(max = 256)
    @Schema(description = "镜像 tag；留空则按时间戳 + 随机后缀自动生成", example = "v1.2.0")
    private String imageTag;

    @Size(max = 262144)
    @Schema(description = "覆盖流水线的内联 Dockerfile；留空则使用流水线配置值", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String dockerfileContent;
}
