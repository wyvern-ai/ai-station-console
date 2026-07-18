package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：创建应用模板请求参数
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "AppTemplateCreateRequest", description = "创建应用模板请求")
public class AppTemplateCreateRequest {

    @NotBlank(message = "TMPL.1001")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "TMPL.1001")
    @Size(max = 100, message = "TMPL.1001")
    @Schema(description = "模板唯一标识，小写字母数字及连字符", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateKey;

    @NotBlank(message = "TMPL.1002")
    @Size(max = 100, message = "TMPL.1002")
    @Schema(description = "模板显示名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @NotBlank(message = "TMPL.1002")
    @Size(max = 50, message = "TMPL.1002")
    @Schema(description = "模板分类", requiredMode = Schema.RequiredMode.REQUIRED)
    private String category;

    @Schema(description = "模板描述")
    private String description;

    @Schema(description = "图标路径或 URL")
    private String icon;

    @Schema(description = "模板版本，默认 1.0.0")
    private String version;

    @NotBlank(message = "TMPL.1003")
    @Schema(description = "统一模板 YAML（含 metadata 节 + schema 节）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateYaml;

    @Schema(description = "模板类型：generic=通用模板 / business=业务专属模板，不填默认为 business")
    private String templateType;
}
