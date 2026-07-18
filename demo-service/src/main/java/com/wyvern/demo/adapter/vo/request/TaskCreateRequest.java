package com.wyvern.demo.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：创建任务请求 VO
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Data
@Schema(description = "创建任务请求")
public class TaskCreateRequest {

    @NotBlank(message = "TASK.1103")
    @Size(max = 200)
    @Schema(description = "任务标题", example = "完成需求文档", requiredMode = Schema.RequiredMode.REQUIRED)
    private String title;

    @Schema(description = "任务描述", example = "详细描述功能点和验收标准")
    private String description;

    @Schema(description = "初始状态，默认 PENDING", example = "PENDING",
            allowableValues = {"PENDING", "IN_PROGRESS", "DONE"})
    private String status;
}
