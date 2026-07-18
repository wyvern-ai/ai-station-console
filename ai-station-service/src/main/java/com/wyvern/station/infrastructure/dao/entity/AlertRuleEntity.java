package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * 功能说明：告警规则实体，对应数据库表 alert_rule
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("alert_rule")
public class AlertRuleEntity extends BaseEntity {

    /**
     * 规则名称
     */
    @TableField("name")
    private String name;

    /**
     * 规则类型
     */
    @TableField("rule_type")
    private String ruleType;

    /**
     * 告警级别：high/medium/low
     */
    @TableField("level")
    private String level;

    /**
     * 触发阈值
     */
    @TableField("threshold")
    private BigDecimal threshold;

    /**
     * 持续触发秒数才告警
     */
    @TableField("duration_sec")
    private Integer durationSec;

    /**
     * 是否启用
     */
    @TableField("enabled")
    private Boolean enabled;

    /**
     * 规则描述
     */
    @TableField("description")
    private String description;
}
