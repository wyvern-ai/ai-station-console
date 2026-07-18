package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
@Schema(name = "HarborRegistryResponse", description = "Harbor（OCI）镜像仓配置（查询/创建/更新返回，不含密码）")
public class HarborRegistryResponse {

    @Schema(description = "主键 ID", example = "1")
    private Long id;

    @Schema(description = "展示名称，在控制台与构建下拉中显示", example = "生产 Harbor")
    private String name;

    @Schema(description = "Registry 根地址，可含协议与端口",
            example = "https://harbor.example.com")
    private String registryUrl;

    @Schema(description = "默认 project 或路径前缀，用于推导镜像 repository path，可为空",
            example = "library")
    private String defaultProjectPrefix;

    @Schema(description = "Registry 登录用户名（Harbor 机器人账号名等）",
            example = "robot$demo+push")
    private String username;

    @Schema(description = "是否作为默认 Harbor 推送目标；同一时刻仅允许一条为 true", example = "true")
    private boolean defaultFlag;
}
