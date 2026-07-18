package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：审计日志响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AuditLogResponse", description = "操作审计日志")
public class AuditLogResponse {

    @Schema(description = "日志 ID")
    private Long id;

    @Schema(description = "操作类型，如 DEPLOY / DELETE / RESTART / SCALE / UPDATE_CONFIG")
    private String operation;

    @Schema(description = "操作类型中文显示名，如 部署 / 删除 / 重启")
    private String operationDisplayName;

    @Schema(description = "操作对象类型，如 Deployment / AppTemplate")
    private String targetType;

    @Schema(description = "操作对象类型中文显示名，如 服务部署 / 应用模板")
    private String targetTypeDisplayName;

    @Schema(description = "操作对象 ID")
    private String targetId;

    @Schema(description = "操作对象名称")
    private String targetName;

    @Schema(description = "操作人")
    private String operator;

    @Schema(description = "操作人 IP")
    private String operatorIp;

    @Schema(description = "操作详情（JSON）")
    private String detail;

    @Schema(description = "执行结果：success / failed")
    private String result;

    @Schema(description = "失败时的错误信息")
    private String errorMessage;

    @Schema(description = "创建时间")
    private String createdAt;
}
