package com.wyvern.demo.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：任务表实体
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("tasks")
public class TaskEntity extends BaseEntity {

    /**
     * 任务标题
     */
    @TableField("title")
    private String title;

    /**
     * 任务描述
     */
    @TableField("description")
    private String description;

    /**
     * 任务状态：PENDING / IN_PROGRESS / DONE
     */
    @TableField("status")
    private String status;
}
