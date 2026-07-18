package com.wyvern.station.adapter.vo.response;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

/**
 * 功能说明：K8s 事件响应 VO
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "K8sEventResponse", description = "Kubernetes 事件信息")
public class K8sEventResponse {

    @Schema(description = "事件类型：Normal / Warning")
    private String type;

    @Schema(description = "事件原因（Reason 字段）")
    private String reason;

    @Schema(description = "事件消息")
    private String message;

    @Schema(description = "关联对象名称")
    private String involvedObjectName;

    @Schema(description = "关联对象类型（如 Pod / Deployment）")
    private String involvedObjectKind;

    @Schema(description = "最后发生时间（ISO 8601 字符串）")
    private String lastTimestamp;

    @Schema(description = "发生次数")
    private Integer count;
}
