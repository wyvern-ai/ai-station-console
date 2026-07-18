package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：Job 任务列表响应 VO
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@Schema(name = "JobTaskResponse", description = "Job 任务列表项")
public class JobTaskResponse {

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

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "最近一次执行状态，无执行记录时为 null")
    private String lastExecutionStatus;

    @Schema(description = "最近一次执行状态中文显示名，无执行记录时为 null")
    private String lastExecutionStatusDisplayName;

    @Schema(description = "最近一次执行时间，无执行记录时为 null")
    private Date lastExecutionTime;

    @Schema(description = "累计执行次数")
    private int executionCount;
}
