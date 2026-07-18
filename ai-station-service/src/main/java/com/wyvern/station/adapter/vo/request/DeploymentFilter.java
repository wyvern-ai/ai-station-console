package com.wyvern.station.adapter.vo.request;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：部署记录过滤器
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(description = "部署记录过滤器")
public class DeploymentFilter {

    @FormProperty("instance_name_like")
    @Parameter(name = "instance_name_like", description = "实例名称模糊匹配")
    private String instanceNameLike;

    @FormProperty("status_eq")
    @Parameter(name = "status_eq", description = "状态精确匹配，可选值参见 DeploymentStatusEnum 枚举",
            schema = @Schema(allowableValues = {"Running", "Pending", "Failed", "Stopped", "Completed", "Deleting", "Unknown"}))
    private String statusEq;

    @FormProperty("template_key_eq")
    @Parameter(name = "template_key_eq", description = "模板标识精确匹配")
    private String templateKeyEq;

    @FormProperty("namespace_eq")
    @Parameter(name = "namespace_eq", description = "命名空间精确匹配")
    private String namespaceEq;

    @FormProperty("instance_type_eq")
    @Parameter(name = "instance_type_eq", description = "实例类型精确匹配：SERVICE=常驻服务 / JOB_TASK=Job任务，默认只返回 SERVICE",
            schema = @Schema(allowableValues = {"SERVICE", "JOB_TASK"}))
    private String InstanceTypeEnumEq;

    @Schema(description = "复杂条件表达式")
    private String whereExpression;
}
