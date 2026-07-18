package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

/**
 * 功能说明：系统信息响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@AllArgsConstructor
@Schema(name = "SystemInfoResponse", description = "系统基本信息")
public class SystemInfoResponse {

    @Schema(description = "系统名称")
    private String name;

    @Schema(description = "系统版本")
    private String version;

    @Schema(description = "系统描述")
    private String description;

    @Schema(description = "Java 版本")
    private String javaVersion;

    @Schema(description = "系统运行时间（毫秒）")
    private long uptime;
}
