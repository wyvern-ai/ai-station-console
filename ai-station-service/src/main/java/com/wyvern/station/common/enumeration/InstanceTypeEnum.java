package com.wyvern.station.common.enumeration;

/**
 * 功能说明：部署记录实例类型枚举
 *
 * <p>与数据库 deployment_record.instance_type 列的值一一对应。</p>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
public enum InstanceTypeEnum {

    /** 常驻服务（Deployment / StatefulSet），部署后持续运行 */
    SERVICE("SERVICE"),

    /** Job 任务，注册后由外部服务调用触发，每次触发生成独立执行记录 */
    JOB_TASK("JOB_TASK");

    private final String code;

    InstanceTypeEnum(String code) {
        this.code = code;
    }

    public String getCode() {
        return code;
    }

    public static InstanceTypeEnum fromCode(String code) {
        for (InstanceTypeEnum t : values()) {
            if (t.code.equals(code)) {
                return t;
            }
        }
        return SERVICE;
    }
}
