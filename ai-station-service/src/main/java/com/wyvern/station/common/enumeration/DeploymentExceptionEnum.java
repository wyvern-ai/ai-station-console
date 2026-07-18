package com.wyvern.station.common.enumeration;

import com.wyvern.station.common.exception.ExceptionDefinition;
import lombok.Getter;

/**
 * 功能说明：部署模块业务异常枚举
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Getter
public enum DeploymentExceptionEnum implements ExceptionDefinition {

    // 参数校验 1000-1099
    INSTANCE_NAME_BLANK("DEPLOY.1001", "Instance name cannot be blank", "实例名称不能为空"),
    INSTANCE_NAME_INVALID("DEPLOY.1002", "Instance name must be lowercase alphanumeric and hyphens only", "实例名称只能包含小写字母、数字和连字符"),
    NAMESPACE_BLANK("DEPLOY.1003", "Namespace cannot be blank", "命名空间不能为空"),
    TEMPLATE_KEY_BLANK("DEPLOY.1004", "Template key cannot be blank", "模板标识不能为空"),
    REPLICAS_INVALID("DEPLOY.1005", "Replicas must be between 1 and 10", "副本数必须在 1 到 10 之间"),
    MANIFEST_YAML_INVALID("DEPLOY.1010", "Manifest YAML is empty or cannot be parsed as K8s resources",
            "清单 YAML 为空或无法解析为有效的 K8s 资源"),

    // 业务逻辑 1100-1199
    DEPLOYMENT_NOT_FOUND("DEPLOY.1101", "Deployment not found", "部署实例不存在"),
    INSTANCE_NAME_EXISTS("DEPLOY.1102", "Instance name already exists in namespace",
            "该命名空间下实例名称已存在。若需更新镜像或配置，请前往「部署管理」页面找到该实例，使用「升级」或「编辑」功能"),
    DEPLOYMENT_NOT_RUNNING("DEPLOY.1103", "Deployment is not in running state", "部署实例当前未处于运行状态"),
    TEMPLATE_NOT_FOUND("DEPLOY.1104", "Referenced app template not found", "引用的应用模板不存在"),
    TEMPLATE_INACTIVE("DEPLOY.1105", "Referenced app template is disabled", "引用的应用模板已被禁用"),
    GENERATOR_NOT_FOUND("DEPLOY.1106", "No K8s resource generator found for template", "未找到对应的 K8s 资源生成器"),
    K8S_APPLY_FAILED("DEPLOY.1107", "Failed to apply K8s resources", "K8s 资源创建失败"),
    K8S_DELETE_FAILED("DEPLOY.1108", "Failed to delete K8s resources", "K8s 资源删除失败"),
    OPERATION_NOT_SUPPORTED("DEPLOY.1109", "Operation not supported for this workload type", "该操作不支持当前工作负载类型（如 Job 不可重启/扩缩容）"),
    K8S_QUERY_FAILED("DEPLOY.1110", "Failed to query K8s resources", "K8s 资源查询失败"),
    K8S_CONNECTION_FAILED("DEPLOY.1111", "Failed to connect to the Kubernetes cluster", "连接 Kubernetes 集群失败");

    private final String errorCode;
    private final String errorMessage;
    private final String errorMessageZn;

    DeploymentExceptionEnum(String errorCode, String errorMessage, String errorMessageZn) {
        this.errorCode = errorCode;
        this.errorMessage = errorMessage;
        this.errorMessageZn = errorMessageZn;
    }

    @Override
    public String getErrorCode() {
        return errorCode;
    }

    @Override
    public String getErrorMessage() {
        return errorMessage;
    }

    @Override
    public String getErrorMessageZn() {
        return errorMessageZn;
    }
}
