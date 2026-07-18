package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：复制应用模板请求参数
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Data
@Schema(name = "AppTemplateCopyRequest", description = "复制应用模板请求")
public class AppTemplateCopyRequest {

    @NotBlank(message = "TMPL.1001")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "TMPL.1001")
    @Size(max = 100, message = "TMPL.1001")
    @Schema(description = "新模板唯一标识，小写字母数字及连字符", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateKey;

    @NotBlank(message = "TMPL.1002")
    @Size(max = 100, message = "TMPL.1002")
    @Schema(description = "新模板显示名称", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    @Schema(description = "模板类型：generic=通用模板 / business=业务专属模板，不填默认为 business")
    private String templateType;
}
