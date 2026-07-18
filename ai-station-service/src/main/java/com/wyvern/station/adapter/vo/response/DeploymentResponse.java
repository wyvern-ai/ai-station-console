package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：部署实例列表响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "DeploymentResponse", description = "部署实例信息")
public class DeploymentResponse {

    @Schema(description = "主键 ID")
    private Long id;

    @Schema(description = "实例名称")
    private String instanceName;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "使用的模板标识")
    private String templateKey;

    @Schema(description = "使用的模板名称")
    private String templateName;

    @Schema(description = "运行状态：Pending/Running/Failed/Stopped/Completed")
    private String status;

    @Schema(description = "运行状态中文显示名，如 运行中 / 失败")
    private String statusDisplayName;

    @Schema(description = "CPU 限制")
    private String cpuLimit;

    @Schema(description = "内存限制")
    private String memoryLimit;

    @Schema(description = "GPU 数量")
    private Integer gpuCount;

    @Schema(description = "副本数")
    private Integer replicas;

    @Schema(description = "部署节点名")
    private String nodeName;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "更新时间")
    private Date updatedAt;

    @Schema(description = "创建人")
    private String createdBy;
}
