package com.wyvern.station.adapter.vo.response;

import com.wyvern.station.common.enumeration.K8sConnectionStateEnum;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：集群列表 / 单集群详情响应
 *
 * <p>{@code connectionState} 语义：仅对活跃集群（{@code active=true}）计算真实状态（CONNECTED/ERROR）；
 * 其他集群始终返回 NOT_CONFIGURED 的占位值 null —— 前端按"未激活"展示即可，无需为每个集群打开客户端。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Data
@Schema(description = "集群详情")
public class ClusterResponse {

    @Schema(description = "集群主键")
    private Long id;

    @Schema(description = "集群名称")
    private String name;

    @Schema(description = "连接方式：KUBECONFIG 或 MANUAL")
    private String connectMode;

    @Schema(description = "API Server 地址（脱敏展示用，不含 Token/证书）")
    private String masterUrl;

    @Schema(description = "控制台在该集群下的默认命名空间")
    private String namespace;

    @Schema(description = "是否已跳过 TLS 校验")
    private Boolean trustCerts;

    @Schema(description = "是否为当前活跃集群")
    private Boolean active;

    @Schema(description = "仅活跃集群有值：当前连接状态 CONNECTED/ERROR")
    private K8sConnectionStateEnum connectionState;

    @Schema(description = "仅活跃集群有值：连接成功后的 K8s 版本")
    private String k8sVersion;

    @Schema(description = "仅活跃集群有值：连接异常时的错误摘要")
    private String message;

    @Schema(description = "备注")
    private String remark;

    @Schema(description = "创建时间")
    private Date createdAt;

    @Schema(description = "最近更新时间")
    private Date updatedAt;
}
