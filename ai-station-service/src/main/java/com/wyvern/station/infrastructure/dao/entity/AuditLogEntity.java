package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：操作审计日志实体，对应数据库表 audit_log
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("audit_log")
public class AuditLogEntity extends BaseEntity {

    /**
     * 操作类型
     */
    @TableField("operation")
    private String operation;

    /**
     * 操作对象类型
     */
    @TableField("target_type")
    private String targetType;

    /**
     * 操作对象 ID
     */
    @TableField("target_id")
    private String targetId;

    /**
     * 操作对象名称
     */
    @TableField("target_name")
    private String targetName;

    /**
     * 操作人
     */
    @TableField("operator")
    private String operator;

    /**
     * 操作人 IP
     */
    @TableField("operator_ip")
    private String operatorIp;

    /**
     * 操作详情 JSON
     */
    @TableField("detail")
    private String detail;

    /**
     * 执行结果：success/failed
     */
    @TableField("result")
    private String result;

    /**
     * 失败时的错误信息
     */
    @TableField("error_message")
    private String errorMessage;
}
