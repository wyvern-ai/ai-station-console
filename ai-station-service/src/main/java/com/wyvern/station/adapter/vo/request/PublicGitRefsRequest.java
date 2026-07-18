package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
@Schema(name = "PublicGitRefsRequest", description = "按公开 HTTPS 地址列出远程分支与 Tag（无需保存凭据）")
public class PublicGitRefsRequest {

    @NotBlank
    @Size(max = 1024)
    @Schema(description = "HTTPS 克隆地址，如 https://github.com/org/repo.git", requiredMode = Schema.RequiredMode.REQUIRED)
    private String gitUrl;
}
