package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：SSH 主机凭据响应（不含 secret / passphrase 敏感字段）
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Data
@Schema(name = "SshCredentialResponse", description = "SSH 主机凭据响应（不含 secret 与 passphrase）")
public class SshCredentialResponse {

    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "凭据名称", example = "prod-node-01")
    private String name;

    @Schema(description = "主机地址", example = "192.168.1.100")
    private String host;

    @Schema(description = "SSH 端口", example = "22")
    private int port;

    @Schema(description = "登录用户名", example = "deploy")
    private String username;

    @Schema(description = "认证方式：PASSWORD | PRIVATE_KEY", example = "PASSWORD")
    private String authType;

    @Schema(description = "可见范围：PRIVATE | SHARED", example = "PRIVATE")
    private String visibility;

    @Schema(description = "创建人", example = "user-001")
    private String createdBy;
}
