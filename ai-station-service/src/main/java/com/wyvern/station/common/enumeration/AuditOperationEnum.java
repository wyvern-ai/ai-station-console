package com.wyvern.station.common.enumeration;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 功能说明：操作审计日志——操作类型枚举
 *
 * <p>数据库存储英文 {@code code}，前端通过后端接口获取 {@code displayName} 展示中文。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Getter
@RequiredArgsConstructor
public enum AuditOperationEnum {

    /**
     * 部署应用实例
     */
    DEPLOY("DEPLOY", "部署"),

    /**
     * 删除资源
     */
    DELETE("DELETE", "删除"),

    /**
     * 重启服务实例
     */
    RESTART("RESTART", "重启"),

    /**
     * 调整副本数
     */
    SCALE("SCALE", "扩缩容"),

    /**
     * 更新部署配置或系统配置
     */
    UPDATE_CONFIG("UPDATE_CONFIG", "更新配置"),

    /**
     * 发布 Job 任务定义（注册，不提交 k3s）
     */
    PUBLISH("PUBLISH", "发布 Job"),

    /**
     * 触发 Job 任务执行
     */
    RUN("RUN", "触发执行"),

    /**
     * 创建资源
     */
    CREATE("CREATE", "创建"),

    /**
     * 更新资源
     */
    UPDATE("UPDATE", "更新"),

    /**
     * 变更模板状态（启用 / 禁用）
     */
    CHANGE_STATUS("CHANGE_STATUS", "变更状态"),

    /**
     * 复制模板
     */
    COPY("COPY", "复制"),

    /**
     * 切换告警规则启用状态
     */
    TOGGLE("TOGGLE", "启停"),

    /**
     * 手动恢复单条告警事件
     */
    RESOLVE("RESOLVE", "恢复告警"),

    /**
     * 批量手动恢复告警事件
     */
    BATCH_RESOLVE("BATCH_RESOLVE", "批量恢复告警"),

    /**
     * 同步内置应用模板
     */
    SYNC_TEMPLATES("SYNC_TEMPLATES", "同步模板"),

    /**
     * 新增 K3s 集群
     */
    CLUSTER_CREATE("CLUSTER_CREATE", "新增集群"),

    /**
     * 修改 K3s 集群配置
     */
    CLUSTER_UPDATE("CLUSTER_UPDATE", "修改集群"),

    /**
     * 切换活跃 K3s 集群
     */
    CLUSTER_ACTIVATE("CLUSTER_ACTIVATE", "切换集群"),

    /**
     * 断开当前活跃 K3s 集群的客户端会话
     */
    DISCONNECT("DISCONNECT", "断开集群"),

    /**
     * 使用已保存参数重新连接活跃 K3s 集群
     */
    RECONNECT("RECONNECT", "重连集群"),

    /**
     * 更新命名空间标签
     */
    UPDATE_LABELS("UPDATE_LABELS", "更新标签"),

    /**
     * 向集群直接应用 YAML
     */
    APPLY_YAML("APPLY_YAML", "应用 YAML"),

    /**
     * 直接应用部署实例的原始 YAML（不经过模板渲染）
     */
    APPLY_RAW_YAML("APPLY_RAW_YAML", "应用原始 YAML"),

    /**
     * 启动镜像构建任务
     */
    IMAGE_BUILD_START("IMAGE_BUILD_START", "镜像构建"),

    /**
     * 取消镜像构建任务
     */
    IMAGE_BUILD_CANCEL("IMAGE_BUILD_CANCEL", "取消镜像构建"),

    /**
     * 创建构建流水线（仅保存配置，不触发构建）
     */
    BUILD_PIPELINE_CREATE("BUILD_PIPELINE_CREATE", "创建流水线"),

    /**
     * 更新构建流水线配置
     */
    BUILD_PIPELINE_UPDATE("BUILD_PIPELINE_UPDATE", "更新流水线"),

    /**
     * 删除构建流水线及其运行记录
     */
    BUILD_PIPELINE_DELETE("BUILD_PIPELINE_DELETE", "删除流水线"),

    /**
     * 触发构建流水线运行（Git / ZIP 来源）
     */
    BUILD_RUN_TRIGGER("BUILD_RUN_TRIGGER", "触发构建"),

    /**
     * 取消运行中的构建
     */
    BUILD_RUN_CANCEL("BUILD_RUN_CANCEL", "取消构建"),

    /**
     * 删除单条构建运行记录
     */
    BUILD_RUN_DELETE("BUILD_RUN_DELETE", "删除构建记录");

    /**
     * 存入数据库的英文 code（与 {@link com.wyvern.station.infrastructure.annotation.AuditLog#operation()} 保持一致）
     */
    private final String code;

    /**
     * 前端显示用中文名称
     */
    private final String displayName;

    /**
     * 功能说明：根据 code 查找枚举，未匹配时返回 {@code null}
     *
     * @param code 英文 code
     * @return 对应枚举，未找到返回 null
     */
    public static AuditOperationEnum fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (AuditOperationEnum e : values()) {
            if (e.code.equals(code)) {
                return e;
            }
        }
        return null;
    }

    /**
     * 功能说明：根据 code 获取中文显示名，未匹配时返回原始 code
     *
     * @param code 英文 code
     * @return 中文显示名，未找到时返回 code 本身
     */
    public static String displayNameOf(String code) {
        AuditOperationEnum e = fromCode(code);
        return e != null ? e.displayName : code;
    }
}
