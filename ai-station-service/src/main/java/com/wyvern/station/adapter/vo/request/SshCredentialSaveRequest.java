package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：创建或更新 SSH 主机凭据请求
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Data
@Schema(name = "SshCredentialSaveRequest", description = "保存 SSH 主机凭据请求（新建或更新）")
public class SshCredentialSaveRequest {

    @NotBlank
    @Size(max = 100)
    @Schema(description = "凭据名称，同一用户下唯一", requiredMode = Schema.RequiredMode.REQUIRED, example = "prod-node-01")
    private String name;

    @NotBlank
    @Size(max = 255)
    @Schema(description = "主机地址（IP 或域名）", requiredMode = Schema.RequiredMode.REQUIRED, example = "192.168.1.100")
    private String host;

    @Min(1) @Max(65535)
    @Schema(description = "SSH 端口", example = "22")
    private int port = 22;

    @NotBlank
    @Size(max = 100)
    @Schema(description = "登录用户名", requiredMode = Schema.RequiredMode.REQUIRED, example = "deploy")
    private String username;

    @Schema(description = "认证方式：PASSWORD | PRIVATE_KEY", allowableValues = {"PASSWORD", "PRIVATE_KEY"}, example = "PASSWORD")
    private String authType = "PASSWORD";

    @Size(max = 65536)
    @Schema(description = "密码 或 SSH 私钥全文（PEM/OpenSSH）。新建时必填；更新时留空表示不修改",
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String secret;

    @Size(max = 500)
    @Schema(description = "SSH 私钥加密口令（仅 PRIVATE_KEY 且私钥有口令时填写）",
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String passphrase;

    @Schema(description = "可见范围：PRIVATE（仅自己）| SHARED（所有人）", allowableValues = {"PRIVATE", "SHARED"}, example = "PRIVATE")
    private String visibility = "PRIVATE";
}
