package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 功能说明：已注册 K3s/K8s 集群实体，对应数据库表 k8s_cluster
 *
 * <p>同一时刻仅允许一条记录 {@code active = true}，作为控制台当前活跃集群。
 * 业务所有 Kubernetes 操作（部署、监控、构建、Exec/Log WebSocket 等）均指向活跃集群。</p>
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("k8s_cluster")
public class K8sClusterEntity extends BaseEntity {

    /**
     * 集群显示名，全局唯一（"生产 K3s"、"研发 K3s"）
     */
    @TableField("name")
    private String name;

    /**
     * 连接方式：KUBECONFIG（粘贴 kubeconfig）或 MANUAL（master-url + token）
     */
    @TableField("connect_mode")
    private String connectMode;

    /**
     * kubeconfig YAML 文本（KUBECONFIG 模式使用）
     */
    @TableField("kubeconfig_content")
    private String kubeconfigContent;

    /**
     * API Server 地址（MANUAL 模式使用；KUBECONFIG 模式由后端写回，展示用）
     */
    @TableField("master_url")
    private String masterUrl;

    /**
     * Bearer Token（MANUAL 模式可选）
     */
    @TableField("token")
    private String token;

    /**
     * 是否跳过 TLS 证书校验
     */
    @TableField("trust_certs")
    private Boolean trustCerts;

    /**
     * 控制台在该集群下的默认命名空间（与部署、Kaniko 构建 Job 一致）
     */
    @TableField("namespace")
    private String namespace;

    /**
     * 是否为当前活跃集群，全表最多一条为 true。
     *
     * <p>数据库列名与 Java 字段均为 {@code active}，无需 {@code @TableField} 重映射；
     * 使用 {@link Boolean} 包装类型而非 {@code boolean} 基本类型，以避开 Lombok 对
     * {@code boolean} 字段生成 {@code isActive()} 与 MP 反射列名推断冲突的历史坑。</p>
     */
    private Boolean active;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;
}
