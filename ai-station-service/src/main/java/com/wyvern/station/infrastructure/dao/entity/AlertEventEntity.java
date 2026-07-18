package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 功能说明：告警事件实体，对应数据库表 alert_event
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("alert_event")
public class AlertEventEntity extends BaseEntity {

    /**
     * 所属 K8s 集群 id，由 TenantLineInnerInterceptor 自动维护，实现多集群告警事件隔离
     */
    @TableField("cluster_id")
    private Long clusterId;

    /**
     * 触发的规则 ID
     */
    @TableField("rule_id")
    private Long ruleId;

    /**
     * 规则名称快照
     */
    @TableField("rule_name")
    private String ruleName;

    /**
     * 告警级别
     */
    @TableField("level")
    private String level;

    /**
     * 告警目标名称
     */
    @TableField("target_name")
    private String targetName;

    /**
     * 告警目标类型：Pod/Node/Job
     */
    @TableField("target_type")
    private String targetType;

    /**
     * 命名空间
     */
    @TableField("namespace")
    private String namespace;

    /**
     * 告警内容
     */
    @TableField("message")
    private String message;

    /**
     * 状态：firing=告警中 / resolved=已恢复
     */
    @TableField("status")
    private String status;

    /**
     * 告警触发时间
     */
    @TableField("fired_at")
    private Date firedAt;

    /**
     * 告警恢复时间
     */
    @TableField("resolved_at")
    private Date resolvedAt;
}
