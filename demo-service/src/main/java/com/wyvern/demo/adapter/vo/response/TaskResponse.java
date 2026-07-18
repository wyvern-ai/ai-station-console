package com.wyvern.demo.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：任务响应 VO
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Data
@Schema(description = "任务响应")
public class TaskResponse {

    @Schema(description = "任务 ID", example = "1")
    private Long id;

    @Schema(description = "任务标题", example = "完成需求文档")
    private String title;

    @Schema(description = "任务描述")
    private String description;

    @Schema(description = "任务状态：PENDING / IN_PROGRESS / DONE", example = "PENDING")
    private String status;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "更新时间")
    private Date updatedAt;
}
