package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "GitCredentialResponse", description = "Git 仓库凭据（查询/创建/更新返回，不含 Token、SSH 私钥与 passphrase）")
public class GitCredentialResponse {

    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "展示名称，在凭据列表与构建下拉中显示", example = "公司 GitLab")
    private String name;

    @Schema(description = "克隆地址。HTTPS 示例：https://git.example.com/group/repo.git；SSH 示例：git@git.example.com:group/repo.git",
            example = "https://github.com/org/service.git")
    private String gitUrl;

    @Schema(description = "认证方式字符串（当前常见取值为 HTTPS、SSH）；未来可能扩展，客户端应容忍未知取值",
            example = "HTTPS")
    private String authType;

    @Schema(description = "HTTPS 场景下的用户名；SSH 时通常为空。使用 Token 时常为 oauth2 或留空",
            example = "oauth2")
    private String username;

    @Schema(description = "是否为默认 Git 代码源（构建等场景优先选中）", example = "false")
    private boolean defaultFlag;
}
