package com.wyvern.station.common.enumeration;

/**
 * 功能说明：Job 任务单次执行状态枚举
 *
 * <p>与数据库 job_execution_record.status 列的值一一对应。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
public enum JobExecutionStatusEnum {

    /** 执行中（Job Pod 正在运行） */
    RUNNING("Running", "执行中"),

    /** 执行成功 */
    COMPLETED("Completed", "已完成"),

    /** 执行失败 */
    FAILED("Failed", "执行失败"),

    /** 状态未知（K8s 查询异常时兜底） */
    UNKNOWN("Unknown", "未知");

    private final String value;
    private final String displayName;

    JobExecutionStatusEnum(String value, String displayName) {
        this.value = value;
        this.displayName = displayName;
    }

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
     * 是否处于活跃状态（即 {@link #RUNNING} 或 {@link #UNKNOWN}）。
     *
     * <p>活跃状态的执行记录需要定时调度器轮询 k3s 同步最新状态，
     * 而终态（{@link #COMPLETED} / {@link #FAILED}）无需再同步。</p>
     *
     * @return 活跃时返回 {@code true}
     */
    public boolean isActive() {
        return this == RUNNING || this == UNKNOWN;
    }

    public static JobExecutionStatusEnum fromValue(String value) {
        for (JobExecutionStatusEnum s : values()) {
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
        JobExecutionStatusEnum s = fromValue(value);
        return s != UNKNOWN ? s.displayName : (value != null ? value : UNKNOWN.displayName);
    }
}
