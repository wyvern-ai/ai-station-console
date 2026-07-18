package com.wyvern.station.adapter.vo.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.util.Map;

/**
 * 功能说明：创建部署实例请求参数
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@Schema(name = "DeploymentCreateRequest", description = "创建部署实例请求")
public class DeploymentCreateRequest {

    @NotBlank(message = "DEPLOY.1001")
    @Pattern(regexp = "^[a-z0-9-]+$", message = "DEPLOY.1002")
    @Schema(description = "实例名称，只能包含小写字母、数字和连字符", requiredMode = Schema.RequiredMode.REQUIRED)
    private String instanceName;

    @Pattern(regexp = "^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?$", message = "DEPLOY.1003")
    @Schema(description = "命名空间，符合 RFC 1123 DNS Label 规范，默认 ai-station")
    private String namespace = "platform";

    @NotBlank(message = "DEPLOY.1004")
    @Schema(description = "模板标识", requiredMode = Schema.RequiredMode.REQUIRED)
    private String templateKey;

    @Min(value = 1, message = "DEPLOY.1005")
    @Max(value = 10, message = "DEPLOY.1005")
    @Schema(description = "副本数（仅 Deployment 类型有效），默认 1")
    private int replicas = 1;

    @Schema(description = "指定部署节点名，为空时由调度器自动分配")
    private String nodeName;

    @Schema(description = "备注")
    private String remark;

    @NotNull(message = "DEPLOY.1006")
    @Schema(description = "部署配置参数（表单提交的完整参数），模板 Schema 定义了字段格式",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private Map<String, Object> config;

    /**
     * 可选：用户在预览步骤中微调后的多文档 YAML（{@code ---} 分隔）。
     * 非空时部署按此清单应用集群，不再由模板引擎重新渲染；须与预览接口语义一致且可解析为 HasMetadata 资源。
     */
    @Schema(description = "可选，确认部署时传入则在预览基础上按此 YAML 应用集群（多文档用 --- 分隔）")
    private String manifestYaml;
}
