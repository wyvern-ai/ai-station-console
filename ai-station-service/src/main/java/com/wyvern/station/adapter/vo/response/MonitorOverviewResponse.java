package com.wyvern.station.adapter.vo.response;

import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 功能说明：监控总览响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "MonitorOverviewResponse", description = "监控总览数据")
public class MonitorOverviewResponse {

    @Schema(description = "K3s/K8s 是否与集群健康连通（connectionState=CONNECTED 时为 true）")
    private boolean k8sConnected;

    @Schema(description = "K3s 连接状态：NOT_CONFIGURED / ERROR / CONNECTED")
    private K8sConnectionStateEnum K8sConnectionStateEnum;

    @Schema(description = "数据库中是否存有 K3s 连接参数（与 k8sConnected 独立，用于区分「未配置」与「已断开」）")
    private boolean k8sStoredConfigPresent;

    @Schema(description = "当前活跃集群主键，无活跃集群时为 null")
    private Long activeClusterId;

    @Schema(description = "当前活跃集群名称")
    private String activeClusterName;

    @Schema(description = "总部署数（含服务实例与 Job 任务）")
    private int totalDeployments;

    @Schema(description = "常驻服务实例数（instance_type=SERVICE）")
    private int serviceCount;

    @Schema(description = "Job 任务数（instance_type=JOB_TASK，已注册待触发）")
    private int jobTaskCount;

    @Schema(description = "运行中数量")
    private int runningCount;

    @Schema(description = "故障数量")
    private int failedCount;

    @Schema(description = "部署中数量")
    private int deployingCount;

    @Schema(description = "节点总数")
    private int totalNodes;

    @Schema(description = "就绪节点数")
    private int readyNodes;

    @Schema(description = "活跃告警数")
    private int activeAlerts;

    @Schema(description = "集群工作负载总数（Deployment + StatefulSet + Job，K3s 未连接时为 0）")
    private int clusterTotalWorkloads;

    @Schema(description = "集群运行中的工作负载数量")
    private int clusterRunningWorkloads;

    @Schema(description = "集群故障的工作负载数量")
    private int clusterFailedWorkloads;

    @Schema(description = "节点信息及资源指标列表（含 CPU/内存使用量）")
    private List<NodeInfoResponse> nodes;

    @Schema(description = "Pod 状态及资源使用列表")
    private List<PodStatusResponse> pods;
}
