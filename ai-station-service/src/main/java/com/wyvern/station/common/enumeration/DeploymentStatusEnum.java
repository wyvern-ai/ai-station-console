package com.wyvern.station.common.enumeration;

import java.util.List;

/**
 * 功能说明：部署实例运行状态枚举
 *
 * <p>与数据库 deployment_record.status 列的值一一对应，请勿随意修改枚举项的 value。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public enum DeploymentStatusEnum {

    /** Job 任务已发布注册，等待外部触发（Job 任务专用初始态） */
    REGISTERED("Registered", "已注册"),

    /** 运行正常 */
    RUNNING("Running", "运行中"),

    /** 等待调度或容器尚未就绪 */
    PENDING("Pending", "调度中"),

    /** 运行失败 */
    FAILED("Failed", "失败"),

    /** 人工停止（终态） */
    STOPPED("Stopped", "已停止"),

    /** Job 执行成功完毕（终态） */
    COMPLETED("Completed", "已完成"),

    /** 删除过渡态，正在清理 K8s 资源 */
    DELETING("Deleting", "删除中"),

    /** 状态未知（K8s 查询异常时兜底） */
    UNKNOWN("Unknown", "未知");

    private final String value;
    private final String displayName;

    DeploymentStatusEnum(String value, String displayName) {
        this.value = value;
        this.displayName = displayName;
    }

    /**
     * 返回数据库存储的字符串值。
     *
     * @return 状态字符串，与 deployment_record.status 一致
     */
    public String getValue() {
        return value;
    }

    /**
     * 返回前端显示用中文名称。
     *
     * @return 中文显示名
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 是否为"不可操作"状态（重启、扩缩容、更新配置均不适用）。
     * <p>Stopped / Completed / Deleting 三种状态下禁止下发 K8s 变更指令。</p>
     *
     * @return 不可操作时 {@code true}
     */
    public boolean isNotOperable() {
        return this == STOPPED || this == COMPLETED || this == DELETING || this == REGISTERED;
    }

    /**
     * 是否为"固定状态"（syncStatus 时直接返回 DB 值，不查询 K8s）。
     * <p>Stopped 为人工终态；Deleting 为过渡态，由清理定时任务负责。</p>
     *
     * @return 固定状态时 {@code true}
     */
    public boolean isFixed() {
        return this == STOPPED || this == DELETING;
    }

    /**
     * 需要定期与 K8s 同步的活跃状态值列表（供 StatusSyncScheduler 使用）。
     * <p>排除：终态 Stopped / Completed 和过渡态 Deleting。</p>
     *
     * @return 活跃状态对应的字符串值列表
     */
    public static List<String> activeValues() {
        return List.of(RUNNING.value, PENDING.value, FAILED.value, UNKNOWN.value);
    }

    /**
     * 需要执行孤儿清理检查的删除过渡态值列表（供 StatusSyncScheduler 使用）。
     *
     * @return 仅含 {@link #DELETING} 对应值的列表
     */
    public static List<String> deletingValues() {
        return List.of(DELETING.value);
    }

    /**
     * 根据字符串值查找对应枚举，找不到时返回 {@link #UNKNOWN}。
     *
     * @param value 数据库或业务侧传入的状态字符串
     * @return 匹配到的枚举；无匹配时为 {@link #UNKNOWN}
     */
    public static DeploymentStatusEnum fromValue(String value) {
        for (DeploymentStatusEnum s : values()) {
            if (s.value.equals(value)) {
                return s;
            }
        }
        return UNKNOWN;
    }

    /**
     * 功能说明：根据 value 获取中文显示名，未匹配时返回原始 value。
     *
     * @param value 数据库存储的状态字符串
     * @return 中文显示名，未找到时返回 value 本身
     */
    public static String displayNameOf(String value) {
        if (value == null || value.isEmpty()) {
            return UNKNOWN.displayName;
        }
        for (DeploymentStatusEnum s : values()) {
            if (s.value.equals(value)) {
                return s.displayName;
            }
        }
        return value;
    }
}
