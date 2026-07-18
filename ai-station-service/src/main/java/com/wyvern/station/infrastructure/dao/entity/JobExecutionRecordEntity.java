package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

/**
 * 功能说明：Job 任务执行记录实体，对应数据库表 job_execution_record
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("job_execution_record")
public class JobExecutionRecordEntity extends BaseEntity {

    /**
     * 所属 K8s 集群 id，由 TenantLineInnerInterceptor 自动维护，实现多集群数据隔离
     */
    @TableField("cluster_id")
    private Long clusterId;

    /**
     * 关联的 deployment_record.id（Job 任务定义）
     */
    @TableField("job_task_id")
    private Long jobTaskId;

    /**
     * 任务实例名（来自 deployment_record.instance_name）
     */
    @TableField("instance_name")
    private String instanceName;

    /**
     * 本次触发创建的 k3s Job 名称（含唯一后缀）
     */
    @TableField("job_name")
    private String jobName;

    /**
     * Kubernetes 命名空间
     */
    @TableField("namespace")
    private String namespace;

    /**
     * 执行状态：Running/Completed/Failed/Unknown
     */
    @TableField("status")
    private String status;

    /**
     * 本次触发的运行时参数覆盖（JSON）
     */
    @TableField("params_json")
    private String paramsJson;

    /**
     * 开始执行时间
     */
    @TableField("started_at")
    private Date startedAt;

    /**
     * 执行结束时间
     */
    @TableField("completed_at")
    private Date completedAt;
}
