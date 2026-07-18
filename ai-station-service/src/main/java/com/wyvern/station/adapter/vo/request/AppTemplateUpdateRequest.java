package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：更新应用模板请求参数（所有字段可选，null 表示不更新）
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AppTemplateUpdateRequest", description = "更新应用模板请求")
public class AppTemplateUpdateRequest {

    @Size(max = 100, message = "TMPL.1002")
    @Schema(description = "模板显示名称")
    private String name;

    @Size(max = 50, message = "TMPL.1002")
    @Schema(description = "模板分类")
    private String category;

    @Schema(description = "模板描述")
    private String description;

    @Schema(description = "图标路径或 URL")
    private String icon;

    @Schema(description = "模板版本")
    private String version;

    @Schema(description = "统一模板 YAML（含 metadata 节 + schema 节），不传则不更新")
    private String templateYaml;

    @Schema(description = "模板类型：generic=通用模板 / business=业务专属模板")
    private String templateType;

    @Schema(description = "状态：active=启用 / inactive=禁用")
    private String status;
}
