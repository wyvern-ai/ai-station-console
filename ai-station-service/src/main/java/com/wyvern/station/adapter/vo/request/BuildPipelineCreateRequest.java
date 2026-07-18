package com.wyvern.station.adapter.vo.request;

import com.fasterxml.jackson.annotation.JsonIgnore;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;
import org.springframework.util.StringUtils;

import java.util.Map;

/**
 * 功能说明：创建构建流水线请求（包含 Git 或 ZIP 来源配置）
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Data
@Schema(name = "BuildPipelineCreateRequest", description = "创建构建流水线")
public class BuildPipelineCreateRequest {

    @NotBlank
    @Size(max = 128)
    @Schema(description = "流水线名称（全局唯一）", requiredMode = Schema.RequiredMode.REQUIRED, example = "demo-service-build")
    private String name;

    @NotBlank
    @Schema(description = "来源类型：GIT 或 ZIP", requiredMode = Schema.RequiredMode.REQUIRED,
            allowableValues = {"GIT", "ZIP"})
    private String sourceType;

    @Schema(description = "已保存的 Git 凭据 ID；GIT 私有仓库时必填，与 publicGitUrl 二选一", example = "1")
    private Long gitCredentialId;

    @Size(max = 512)
    @Schema(description = "公开 HTTPS 克隆地址；与 gitCredentialId 二选一", example = "https://github.com/org/repo.git")
    private String publicGitUrl;

    @NotNull
    @Schema(description = "推送目标 Harbor ID", requiredMode = Schema.RequiredMode.REQUIRED, example = "1")
    private Long harborRegistryId;

    @Size(max = 512)
    @Schema(description = "镜像 repository path（不含 registry 与 tag）；留空自动推导", example = "myproject/my-service")
    private String userRepositoryPath;

    @Schema(description = "默认 Git 引用类型（branch / tag）；触发运行时如未指定则使用此默认值",
            allowableValues = {"branch", "tag"}, example = "branch")
    private String defaultGitRefType;

    @Size(max = 512)
    @Schema(description = "默认 Git 分支/Tag 名；触发运行时如未指定则使用此默认值", example = "main")
    private String defaultGitRefName;

    @Size(max = 512)
    @Schema(description = "Dockerfile 相对路径；留空默认 Dockerfile", example = "Dockerfile")
    private String dockerfilePath;

    @Size(max = 262144)
    @Schema(description = "内联 Dockerfile 内容（优先级高于仓库内同名文件）", accessMode = Schema.AccessMode.WRITE_ONLY)
    private String dockerfileContent;

    @Schema(description = "默认 build-arg，键值对")
    private Map<String, String> buildArgs;

    @JsonIgnore
    @AssertTrue(message = "GIT 来源时请二选一：填写「公开 HTTPS 地址」或选择「已保存的 Git 凭据」")
    public boolean isGitSourceValid() {
        if (!"GIT".equalsIgnoreCase(sourceType)) {
            return true;
        }
        boolean hasPublic = StringUtils.hasText(publicGitUrl);
        boolean hasCred = gitCredentialId != null;
        return hasPublic ^ hasCred;
    }
}
