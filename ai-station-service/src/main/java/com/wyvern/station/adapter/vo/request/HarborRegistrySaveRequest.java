package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：保存或更新 Harbor（OCI）镜像仓库凭据，供镜像构建推送使用
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Data
@Schema(name = "HarborRegistrySaveRequest", description = "保存 Harbor 镜像仓请求（新建或更新）")
public class HarborRegistrySaveRequest {

    @NotBlank
    @Size(max = 100)
    @Schema(description = "展示名称，在控制台与构建下拉中显示", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "生产 Harbor")
    private String name;

    @NotBlank
    @Size(max = 512)
    @Schema(description = "Registry 根地址，可含协议与端口，如 https://harbor.example.com 或 harbor.example.com:443",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "https://harbor.example.com")
    private String registryUrl;

    @Size(max = 256)
    @Schema(description = "默认 project 或路径前缀，用于推导镜像 repository path，可为空",
            example = "library")
    private String defaultProjectPrefix;

    @NotBlank
    @Size(max = 256)
    @Schema(description = "Registry 登录用户名（Harbor 机器人账号名等）", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "robot$demo+push")
    private String username;

    @Size(max = 2048)
    @Schema(description = "Registry 密码或机器人 Secret；新建时必填，更新时留空表示不修改",
            accessMode = Schema.AccessMode.WRITE_ONLY,
            example = "******")
    private String password;

    @Schema(description = "是否作为默认 Harbor 推送目标；同一时刻仅允许一条为 true", example = "true")
    private boolean defaultFlag;
}
