package com.wyvern.station.adapter.vo.response;

import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：活跃集群状态（供顶栏状态 Tag / 监控总览使用）
 *
 * <p>替代老的 {@code K8sStatusResponse}：扁平地展示"当前活跃集群是谁、是否连接、异常原因"。
 * 没有活跃集群时 {@code connectionState=NOT_CONFIGURED}，其余字段为 null。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Data
@Schema(description = "当前活跃集群状态")
public class ActiveClusterStatusResponse {

    @Schema(description = "是否已与活跃集群建立健康连接")
    private boolean connected;

    @Schema(description = "是否已注册任意集群（即数据库中是否存在 k8s_cluster 记录）")
    private boolean anyClusterRegistered;

    @Schema(description = "活跃集群主键，无活跃集群时为 null")
    private Long activeClusterId;

    @Schema(description = "活跃集群名称")
    private String activeClusterName;

    @Schema(description = "API Server 地址")
    private String masterUrl;

    @Schema(description = "控制台在该集群下的默认命名空间")
    private String namespace;

    @Schema(description = "K3s 版本号，连接成功后填充")
    private String k8sVersion;

    @Schema(description = "连接方式 KUBECONFIG / MANUAL")
    private String connectMode;

    @Schema(description = "连接状态：NOT_CONFIGURED / ERROR / CONNECTED")
    private K8sConnectionStateEnum connectionState;

    @Schema(description = "补充说明或错误信息")
    private String message;
}
