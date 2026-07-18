package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：应用模板实体，对应数据库表 app_template
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_template")
public class AppTemplateEntity extends BaseEntity {

    /**
     * 模板唯一标识，如 ai-service / redis
     */
    @TableField("template_key")
    private String templateKey;

    /**
     * 模板显示名称
     */
    @TableField("name")
    private String name;

    /**
     * 模板分类
     */
    @TableField("category")
    private String category;

    /**
     * 模板描述
     */
    @TableField("description")
    private String description;

    /**
     * 图标路径或 URL
     */
    @TableField("icon")
    private String icon;

    /**
     * 模板版本
     */
    @TableField("version")
    private String version;

    /**
     * 统一模板 YAML（含 metadata 节 + schema 节）
     */
    @TableField("template_yaml")
    private String templateYaml;

    /**
     * 模板类型：generic=通用模板 / business=业务专属模板
     */
    @TableField("template_type")
    private String templateType;

    /**
     * 状态：active=启用 / inactive=禁用
     */
    @TableField("status")
    private String status;
}
