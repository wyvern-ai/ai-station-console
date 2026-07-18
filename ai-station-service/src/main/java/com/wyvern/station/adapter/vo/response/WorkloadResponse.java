package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：K8s 工作负载视图 VO（只读，直接从集群实时查询）
 *
 * @author wyvern
 * @since 2026-04-01
 * @version 1.0
 */
@Data
@Schema(description = "K8s 工作负载信息")
public class WorkloadResponse {

    @Schema(description = "工作负载名称")
    private String name;

    @Schema(description = "类型：Deployment / StatefulSet / Job")
    private String kind;

    @Schema(description = "命名空间")
    private String namespace;

    @Schema(description = "期望副本数（Job 为 completions）")
    private Integer desiredReplicas;

    @Schema(description = "就绪副本数（Job 为 succeeded）")
    private Integer readyReplicas;

    @Schema(description = "容器镜像列表")
    private List<String> images;

    @Schema(description = "状态：Running / Pending / Failed / Completed / Unknown")
    private String status;

    @Schema(description = "创建时间（ISO-8601）")
    private String creationTime;

    @Schema(description = "是否由本系统管理（含 managed-by=ai-station 标签）")
    private boolean managedByStation;
}
