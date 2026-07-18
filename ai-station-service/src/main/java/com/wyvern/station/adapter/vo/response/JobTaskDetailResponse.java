package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;
import java.util.List;

/**
 * 功能说明：Job 任务详情响应 VO
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "JobTaskDetailResponse", description = "Job 任务详情")
public class JobTaskDetailResponse {

    @Schema(description = "任务 ID")
    private Long id;

    @Schema(description = "任务实例名")
    private String instanceName;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "使用的模板标识")
    private String templateKey;

    @Schema(description = "使用的模板名称")
    private String templateName;

    @Schema(description = "任务状态（Registered）")
    private String status;

    @Schema(description = "任务状态中文显示名，如 已注册")
    private String statusDisplayName;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "配置快照 JSON（记录了注册时的默认参数值）")
    private String configJson;

    @Schema(description = """
            业务输入参数 JSON Schema（与模板 schemaJson 一致），描述触发接口 input 字段可传哪些 key。
            调用 POST /api/v1/job-tasks/{id}/executions 时，input 中的 key 应来自此 schema。
            基础设施参数（镜像/CPU/内存/GPU）已在发布时固定，不会出现在此 schema 中。
            未传的字段将沿用注册时 configJson 中的默认值。""")
    private String paramSchema;

    @Schema(description = "触发接口路径，格式：POST {triggerApiPath}，Body 为 {\"input\": {...}}（可选）")
    private String triggerApiPath;

    @Schema(description = "最近执行记录（最多 10 条）")
    private List<JobExecutionResponse> recentExecutions;
}
