package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：应用模板筛选元数据响应 VO。
 *
 * <p>前端通过此 VO 获取模板状态、分类、类型的可选枚举列表，无需在前端硬编码 code → displayName 的映射关系。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "AppTemplateMetaResponse", description = "应用模板筛选元数据")
public class AppTemplateMetaResponse {

    @Schema(description = "模板状态列表")
    private List<EnumOptionResponse> statuses;

    @Schema(description = "模板分类列表")
    private List<EnumOptionResponse> categories;

    @Schema(description = "模板类型列表")
    private List<EnumOptionResponse> templateTypes;
}
