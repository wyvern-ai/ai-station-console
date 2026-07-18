package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：保存或更新 Git 仓库凭据（HTTPS Token/密码 或 SSH 私钥），供镜像构建拉取代码与分支列表使用
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Data
@Schema(name = "GitCredentialSaveRequest", description = "保存 Git 仓库凭据请求（新建或更新）")
public class GitCredentialSaveRequest {

    @NotBlank
    @Size(max = 100)
    @Schema(description = "展示名称，在凭据列表与构建下拉中显示", requiredMode = Schema.RequiredMode.REQUIRED,
            example = "公司 GitLab")
    private String name;

    @NotBlank
    @Size(max = 1024)
    @Schema(description = "克隆地址。HTTPS 示例：https://git.example.com/group/repo.git；SSH 示例：git@git.example.com:group/repo.git",
            requiredMode = Schema.RequiredMode.REQUIRED,
            example = "https://github.com/org/service.git")
    private String gitUrl;

    @Schema(description = "认证方式字符串（当前常见取值为 HTTPS、SSH）；扩展取值时仍以字符串传递，无需随枚举版本升级客户端",
            allowableValues = {"HTTPS", "SSH"},
            example = "HTTPS")
    private String authType = "HTTPS";

    @Size(max = 256)
    @Schema(description = "HTTPS 可选用户名；使用 Token 时常留空或填 oauth2", example = "oauth2")
    private String username;

    @Size(max = 65536)
    @Schema(description = "HTTPS：Personal Access Token 或账户密码。新建且 authType=HTTPS 时必填；更新时留空表示不修改",
            accessMode = Schema.AccessMode.WRITE_ONLY,
            example = "******")
    private String token;

    @Size(max = 65536)
    @Schema(description = "SSH：私钥全文（PEM / OpenSSH）。新建且 authType=SSH 时必填；更新时留空表示不修改",
            accessMode = Schema.AccessMode.WRITE_ONLY)
    private String sshPrivateKey;

    @Size(max = 512)
    @Schema(description = "SSH 私钥加密口令；仅当私钥文件带 passphrase 时填写",
            accessMode = Schema.AccessMode.WRITE_ONLY,
            example = "******")
    private String sshPassphrase;

    @Schema(description = "设为默认 Git 代码源；同一时刻仅允许一条为默认", example = "false")
    private boolean defaultFlag;
}
