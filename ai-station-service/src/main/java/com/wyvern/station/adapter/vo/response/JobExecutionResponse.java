package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：Job 任务单次执行记录响应 VO
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "JobExecutionResponse", description = "Job 任务单次执行记录")
public class JobExecutionResponse {

    @Schema(description = "执行记录 ID")
    private Long id;

    @Schema(description = "关联的 Job 任务 ID")
    private Long jobTaskId;

    @Schema(description = "任务实例名")
    private String instanceName;

    @Schema(description = "本次触发创建的 k3s Job 名称（含唯一后缀）")
    private String jobName;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "执行状态：Running/Completed/Failed/Unknown")
    private String status;

    @Schema(description = "执行状态中文显示名，如 执行中 / 已完成")
    private String statusDisplayName;

    @Schema(description = "开始执行时间")
    private Date startedAt;

    @Schema(description = "执行结束时间")
    private Date completedAt;

    @Schema(description = "触发时间")
    private Date createdAt;

    @Schema(description = "触发人")
    private String createdBy;
}
