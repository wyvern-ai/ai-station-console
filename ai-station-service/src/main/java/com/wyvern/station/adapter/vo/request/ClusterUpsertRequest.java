package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 功能说明：集群创建/编辑请求
 *
 * <p>根据 {@code connectMode} 不同，必填字段不同：<br>
 * - KUBECONFIG: {@code kubeconfigContent} 必填；<br>
 * - MANUAL: {@code masterUrl} 必填，{@code token} / {@code trustCerts} 可选。</p>
 *
 * <p>{@code activateOnSuccess=true} 时，后端在连接校验通过后会把该集群设为活跃集群
 * 并关闭所有旧集群的 Pod Exec/Log WebSocket 会话。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Data
@Schema(description = "集群创建/编辑请求")
public class ClusterUpsertRequest {

    @NotBlank(message = "集群名称不能为空")
    @Size(max = 100, message = "集群名称长度不得超过 100 个字符")
    @Schema(description = "集群显示名（全局唯一）", requiredMode = Schema.RequiredMode.REQUIRED)
    private String name;

    /**
     * 取值参考 {@link com.wyvern.station.common.enumeration.K8sConnectModeEnum}。
     * 正则与枚举常量名严格对齐，新增取值时两处需同步更新。
     */
    @NotBlank(message = "连接方式不能为空")
    @Pattern(regexp = "KUBECONFIG|MANUAL", message = "connectMode 只支持 KUBECONFIG 或 MANUAL")
    @Schema(description = "连接方式：KUBECONFIG 或 MANUAL", requiredMode = Schema.RequiredMode.REQUIRED)
    private String connectMode;

    @Schema(description = "kubeconfig YAML 文本（KUBECONFIG 模式必填）")
    private String kubeconfigContent;

    @Pattern(regexp = "^(https?://.+)?$", message = "API Server 地址须以 http:// 或 https:// 开头")
    @Schema(description = "API Server 地址（MANUAL 模式必填，例如 https://192.168.1.100:6443）")
    private String masterUrl;

    @Schema(description = "Bearer Token（MANUAL 模式可选）")
    private String token;

    @Schema(description = "是否跳过 TLS 证书校验，默认 false")
    private boolean trustCerts;

    @Size(max = 100, message = "命名空间长度不得超过 100 个字符")
    @Schema(description = "控制台在该集群下的默认命名空间，留空则使用 platform")
    private String namespace;

    @Size(max = 255)
    @Schema(description = "备注")
    private String remark;

    @Schema(description = "是否在连接成功后立即激活此集群；首次添加时无其他活跃集群时强制为 true")
    private boolean activateOnSuccess;
}
