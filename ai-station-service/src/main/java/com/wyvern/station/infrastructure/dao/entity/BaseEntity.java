package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：实体基类，提供通用审计字段（主键、创建/更新时间和操作人）
 * <p>所有业务 Entity 均应继承此类，审计字段由 MybatisPlusConfig 自动填充</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Data
public class BaseEntity {

    /**
     * 主键，自增
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 创建时间，INSERT 时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private Date createdAt;

    /**
     * 最近更新时间，INSERT 和 UPDATE 时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Date updatedAt;

    /**
     * 创建人标识，INSERT 时自动填充
     */
    @TableField(fill = FieldFill.INSERT)
    private String createdBy;

    /**
     * 最近更新人标识，INSERT 和 UPDATE 时自动填充
     */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updatedBy;
}
