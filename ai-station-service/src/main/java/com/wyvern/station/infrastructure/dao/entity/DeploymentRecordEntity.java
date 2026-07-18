package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：部署记录实体，对应数据库表 deployment_record
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("deployment_record")
public class DeploymentRecordEntity extends BaseEntity {

    /**
     * 所属 K8s 集群 id；由 MyBatis-Plus TenantLineInnerInterceptor 在 INSERT 时自动填充为
     * 当前活跃集群 id，SELECT/UPDATE/DELETE 时自动追加 {@code WHERE cluster_id = ?} 条件，
     * 实现切换集群后业务数据的彻底隔离
     */
    @TableField("cluster_id")
    private Long clusterId;

    /**
     * 实例名称（k8s 资源名）
     */
    @TableField("instance_name")
    private String instanceName;

    /**
     * Kubernetes 命名空间
     */
    @TableField("namespace")
    private String namespace;

    /**
     * 使用的模板标识
     */
    @TableField("template_key")
    private String templateKey;

    /**
     * 使用的模板名称快照
     */
    @TableField("template_name")
    private String templateName;

    /**
     * 运行状态：Pending/Running/Failed/Stopped/Completed
     */
    @TableField("status")
    private String status;

    /**
     * 部署配置快照 JSON
     */
    @TableField("config_json")
    private String configJson;

    /**
     * 生成的 K8s 资源 YAML 列表 JSON
     */
    @TableField("resource_json")
    private String resourceJson;

    /**
     * CPU 限制，如 1000m
     */
    @TableField("cpu_limit")
    private String cpuLimit;

    /**
     * 内存限制，如 2Gi
     */
    @TableField("memory_limit")
    private String memoryLimit;

    /**
     * GPU 数量
     */
    @TableField("gpu_count")
    private Integer gpuCount;

    /**
     * 副本数
     */
    @TableField("replicas")
    private Integer replicas;

    /**
     * 指定部署节点名
     */
    @TableField("node_name")
    private String nodeName;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 实例类型：SERVICE=常驻服务 / JOB_TASK=Job任务
     */
    @TableField("instance_type")
    private String InstanceTypeEnum;
}
