package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：系统配置实体，对应数据库表 system_config
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("system_config")
public class SystemConfigEntity extends BaseEntity {

    /**
     * 配置键，全局唯一
     */
    @TableField("config_key")
    private String configKey;

    /**
     * 配置值
     */
    @TableField("config_value")
    private String configValue;

    /**
     * 配置说明
     */
    @TableField("description")
    private String description;
}
