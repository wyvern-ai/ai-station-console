package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：成功构建运行过滤器（用于镜像选取弹窗查询）
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Data
@Schema(description = "成功构建运行过滤器")
public class BuildRunFilter {

    @FormProperty("full_image_reference_like")
    @Parameter(name = "full_image_reference_like", description = "镜像路径模糊匹配（含仓库地址与 tag）")
    private String fullImageReferenceLike;

    @FormProperty("pipeline_id_eq")
    @Parameter(name = "pipeline_id_eq", description = "流水线 ID 精确匹配")
    private String pipelineIdEq;

    @Schema(description = "复杂条件表达式")
    private String whereExpression;
}
