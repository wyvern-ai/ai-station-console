package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：应用模板响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AppTemplateResponse", description = "应用模板信息")
public class AppTemplateResponse {

    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "模板唯一标识")
    private String templateKey;

    @Schema(description = "模板显示名称")
    private String name;

    @Schema(description = "模板分类")
    private String category;

    @Schema(description = "模板分类中文名称")
    private String categoryDisplayName;

    @Schema(description = "模板描述")
    private String description;

    @Schema(description = "图标路径或 URL")
    private String icon;

    @Schema(description = "模板版本")
    private String version;

    @Schema(description = "统一模板 YAML（含 metadata 节 + schema 节），供模板管理页编辑")
    private String templateYaml;

    @Schema(description = "从 templateYaml 提取的 JSON Schema 字符串，供部署表单渲染器使用")
    private String schemaJson;

    @Schema(description = "从 templateYaml.metadata 提取的资源类型：Deployment / StatefulSet / Job，供前端区分操作入口")
    private String resourceType;

    @Schema(description = "从 templateYaml.metadata 提取的默认命名空间，部署表单预选用")
    private String defaultNamespace;

    @Schema(description = "模板类型：generic=通用模板 / business=业务专属模板")
    private String templateType;

    @Schema(description = "模板类型中文名称")
    private String templateTypeDisplayName;

    @Schema(description = "状态：active=启用 / inactive=禁用")
    private String status;

    @Schema(description = "状态中文显示名，如 启用 / 禁用")
    private String statusDisplayName;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
