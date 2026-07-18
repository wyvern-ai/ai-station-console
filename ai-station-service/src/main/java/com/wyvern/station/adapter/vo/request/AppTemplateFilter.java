package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：应用模板过滤器，与 GET /app-templates/page 和 GET /app-templates/list 接口配合使用
 * <p>字段命名约定：Java 字段驼峰 + {@code @FormProperty("{field}_{op}")} 下划线</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(description = "应用模板过滤器")
public class AppTemplateFilter {

    @FormProperty("name_like")
    @Parameter(name = "name_like", description = "名称模糊匹配")
    private String nameLike;

    @FormProperty("category_eq")
    @Parameter(name = "category_eq", description = "分类精确匹配")
    private String categoryEq;

    @FormProperty("status_eq")
    @Parameter(name = "status_eq", description = "状态精确匹配",
            schema = @Schema(allowableValues = {"active", "inactive"}))
    private String statusEq;

    @FormProperty("template_key_eq")
    @Parameter(name = "template_key_eq", description = "模板标识精确匹配")
    private String templateKeyEq;

    @FormProperty("template_type_eq")
    @Parameter(name = "template_type_eq", description = "模板类型精确匹配",
            schema = @Schema(allowableValues = {"generic", "business"}))
    private String templateTypeEq;

    @Schema(description = "复杂条件表达式（AND/OR/括号组合），示例：(name_like=foo)&status_eq=active")
    private String whereExpression;
}
