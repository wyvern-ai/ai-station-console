package com.wyvern.demo.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：更新任务请求 VO（全部字段可选，null 表示不更新）
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Data
@Schema(description = "更新任务请求")
public class TaskUpdateRequest {

    @Size(max = 200)
    @Schema(description = "任务标题", example = "完成需求文档")
    private String title;

    @Schema(description = "任务描述")
    private String description;

    @Schema(description = "任务状态", example = "IN_PROGRESS",
            allowableValues = {"PENDING", "IN_PROGRESS", "DONE"})
    private String status;
}
