package com.wyvern.station.infrastructure.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.util.Date;

/**
 * 功能说明：Pod 重启次数快照实体，对应 pod_restart_snapshot 表
 * <p>每次状态同步时记录当前累计重启次数，供告警引擎计算滑动时间窗口内的增量</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Data
@TableName("pod_restart_snapshot")
public class PodRestartSnapshotEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 所属 K8s 集群 id，由 TenantLineInnerInterceptor 自动维护；
     * 避免切换集群后告警引擎用 A 集群历史快照对 B 集群的 restartCount 做差造成抖动
     */
    @TableField("cluster_id")
    private Long clusterId;

    /** Pod 名称 */
    @TableField("pod_name")
    private String podName;

    /** K8s 命名空间 */
    @TableField("namespace")
    private String namespace;

    /** 采集时刻的累计重启次数 */
    @TableField("restart_count")
    private Integer restartCount;

    /** 快照采集时间 */
    @TableField("recorded_at")
    private Date recordedAt;
}
