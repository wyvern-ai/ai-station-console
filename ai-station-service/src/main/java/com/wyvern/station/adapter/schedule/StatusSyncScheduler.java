package com.wyvern.station.adapter.schedule;

import com.wyvern.station.common.enumeration.DeploymentStatusEnum;
import com.wyvern.station.common.enumeration.InstanceTypeEnum;
import com.wyvern.station.common.enumeration.JobExecutionStatusEnum;
import com.wyvern.station.infrastructure.dao.JobExecutionRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.dao.PodRestartSnapshotDaoService;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.dao.entity.PodRestartSnapshotEntity;
import com.wyvern.station.infrastructure.k8s.K8sClientFacade;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.wyvern.station.infrastructure.k8s.K8sMetricsClient;
import com.wyvern.station.infrastructure.k8s.generator.AbstractK8sResourceGenerator.WorkloadType;
import com.wyvern.station.infrastructure.k8s.generator.K8sResourceGeneratorRegistry;
import jakarta.annotation.Resource;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

/**
 * 功能说明：部署状态定时同步调度器
 * <p>职责：<br>
 * 1. 定期同步活跃部署的 K8s 运行状态到数据库<br>
 * 2. 自动清理因 DB 删除失败而残留的 "Deleting" 孤儿记录<br>
 * 3. 定期保存 Pod 重启次数快照，供 RESTART_LIMIT 告警规则做滑动窗口计算
 * </p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StatusSyncScheduler {

    private final DeploymentRecordDaoService     deploymentRecordDaoService;
    private final JobExecutionRecordDaoService   jobExecutionRecordDaoService;
    private final K8sClientFacade                k8sClientFacade;
    private final K8sClientHolder                k8sClientHolder;
    private final K8sResourceGeneratorRegistry   generatorRegistry;
    private final K8sMetricsClient               k8sMetricsClient;
    private final PodRestartSnapshotDaoService   podRestartSnapshotDaoService;

    /**
     * 快照保留时长（小时）：超过此时间的快照将被定期清理
     * 默认 2 小时，覆盖最大 durationSec = 3600s（1 小时）的窗口并有余量
     */
    private static final int SNAPSHOT_RETENTION_HOURS = 2;

    /**
     * 需要同步状态的活跃态集合（排除终态 Stopped/Completed 和过渡态 Deleting）
     */
    private static final List<String> ACTIVE_STATUSES = DeploymentStatusEnum.activeValues();

    /**
     * 需要执行孤儿清理检查的删除过渡态集合
     */
    private static final List<String> DELETING_STATUSES = DeploymentStatusEnum.deletingValues();

    /**
     * K8s 状态同步线程池，由 {@link com.wyvern.station.infrastructure.config.ThreadPoolConfig} 统一配置
     */
    @Resource(name = "k8sSyncExecutor")
    private Executor k8sSyncExecutor;

    /**
     * 功能说明：定期同步活跃部署状态 + 清理孤儿 Deleting 记录 + 保存 Pod 重启快照
     * <p>间隔由 {@code k8s.sync-interval-ms} 配置（默认 30 秒）</p>
     */

    @Scheduled(fixedDelayString = "${k8s.sync-interval-ms:30000}")
    public void syncDeploymentStatusEnum() {
        try {
            if (!k8sClientFacade.isConnected()) {
                log.debug("[StatusSync] K3s 未连接，跳过状态同步与 Pod 快照");
                return;
            }
            // 按状态 + 实例类型精确查询，仅同步常驻服务（JOB_TASK 的执行状态由独立逻辑管理）
            List<DeploymentRecordEntity> deletingRecords =
                    deploymentRecordDaoService.findByStatusesAndInstanceTypeEnum(
                            DELETING_STATUSES, InstanceTypeEnum.SERVICE.getCode());
            List<DeploymentRecordEntity> activeRecords =
                    deploymentRecordDaoService.findByStatusesAndInstanceTypeEnum(
                            ACTIVE_STATUSES, InstanceTypeEnum.SERVICE.getCode());

            // 1. 清理 Deleting 孤儿记录
            cleanupDeletingRecords(deletingRecords);

            // 2. 并发同步活跃部署状态
            if (!activeRecords.isEmpty()) {
                log.debug("[StatusSync] 并发同步 {} 个活跃部署状态", activeRecords.size());
                List<CompletableFuture<Void>> futures = activeRecords.stream()
                        .map(record -> CompletableFuture.runAsync(() -> {
                            try {
                                String newStatus = resolveStatusFromK8s(record);
                                if (!newStatus.equals(record.getStatus())) {
                                    deploymentRecordDaoService.updateStatus(record.getId(), newStatus);
                                    log.info("[StatusSync] 状态变更 {}/{}: {} -> {}",
                                            record.getNamespace(), record.getInstanceName(),
                                            record.getStatus(), newStatus);
                                }
                            } catch (Exception e) {
                                log.warn("[StatusSync] 同步实例状态失败: {}/{}",
                                        record.getNamespace(), record.getInstanceName(), e);
                            }
                        }, k8sSyncExecutor))
                        .toList();
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]))
                        .orTimeout(20, TimeUnit.SECONDS)
                        .exceptionally(ex -> {
                            log.warn("[StatusSync] 状态同步批次超时或出现异常: {}", ex.getMessage());
                            return null;
                        })
                        .join();
            }

            // 3. 同步活跃 Job 执行记录状态（Running/Unknown）
            syncJobExecutionStatusEnumes();

            // 4. 保存 Pod 重启快照（同时清理过期快照）
            snapshotPodRestartCounts();

        } catch (Exception e) {
            log.error("[StatusSync] 调度异常", e);
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Deleting 孤儿清理
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：对处于 "Deleting" 状态的记录进行 K8s 存活检查，确认资源不存在后才删除 DB 记录
     *
     * <p>使用 {@link K8sClientFacade#resourceExists} 而非状态查询方法的原因：
     * <ul>
     *   <li>状态查询（如 {@code getDeploymentStatusEnum}）在 K8s API 异常时会吞掉异常并返回 "Unknown"，
     *       导致无法区分"资源确实不存在"与"API 暂时不可用"两种情况</li>
     *   <li>{@code resourceExists} 在 API 异常时会直接抛出异常（不吞），catch 到异常则跳过本次清理，
     *       下次调度周期再重试，彻底消除因 K8s 短暂不可用导致的误删风险</li>
     * </ul>
     * </p>
     */
    private void cleanupDeletingRecords(List<DeploymentRecordEntity> deletingRecords) {
        if (deletingRecords.isEmpty()) {
            return;
        }
        log.debug("[StatusSync] 检查 {} 条 Deleting 孤儿记录", deletingRecords.size());

        for (DeploymentRecordEntity record : deletingRecords) {
            WorkloadType type = generatorRegistry.resolveWorkloadType(
                    record.getTemplateKey(), record.getConfigJson());
            try {
                boolean exists = k8sClientFacade.resourceExists(
                        record.getInstanceName(), record.getNamespace(), type);
                if (!exists) {
                    // 资源确认不存在 → 安全删除 DB 孤儿记录
                    deploymentRecordDaoService.deleteById(record.getId());
                    log.info("[StatusSync] 清理孤儿 Deleting 记录（K8s 资源已不存在）: {}/{}",
                            record.getNamespace(), record.getInstanceName());
                }
            } catch (Exception e) {
                // K8s API 暂时不可用（非资源不存在），跳过本次清理，下次调度周期重试
                log.debug("[StatusSync] K8s API 暂时不可用，Deleting 记录清理延迟到下次周期: {}/{}, 错误: {}",
                        record.getNamespace(), record.getInstanceName(), e.getMessage());
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Job 执行记录状态同步
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：同步处于活跃状态（Running / Unknown）的 Job 执行记录
     */
    private void syncJobExecutionStatusEnumes() {
        List<String> activeExecutionStatuses = List.of(
                JobExecutionStatusEnum.RUNNING.getValue(),
                JobExecutionStatusEnum.UNKNOWN.getValue());
        List<JobExecutionRecordEntity> activeExecutions =
                jobExecutionRecordDaoService.findByStatuses(activeExecutionStatuses);
        if (activeExecutions.isEmpty()) {
            return;
        }
        log.debug("[StatusSync] 同步 {} 条活跃 Job 执行记录", activeExecutions.size());
        for (JobExecutionRecordEntity execution : activeExecutions) {
            try {
                String newStatus = k8sClientFacade.getJobStatus(
                        execution.getJobName(), execution.getNamespace());
                if (!newStatus.equals(execution.getStatus())) {
                    if (JobExecutionStatusEnum.COMPLETED.getValue().equals(newStatus)
                            || JobExecutionStatusEnum.FAILED.getValue().equals(newStatus)) {
                        JobExecutionRecordEntity update = new JobExecutionRecordEntity();
                        update.setStatus(newStatus);
                        update.setCompletedAt(new Date());
                        jobExecutionRecordDaoService.updateById(execution.getId(), update);
                    } else {
                        jobExecutionRecordDaoService.updateStatus(execution.getId(), newStatus);
                    }
                    log.info("[StatusSync] Job 执行记录状态变更: jobName={}, {} -> {}",
                            execution.getJobName(), execution.getStatus(), newStatus);
                }
            } catch (Exception e) {
                log.warn("[StatusSync] 同步 Job 执行记录状态失败: jobName={}", execution.getJobName(), e);
            }
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Pod 重启快照
    // ──────────────────────────────────────────────────────────────────────

    /**
     * 功能说明：保存当前时刻各 Pod 的累计重启次数快照，并清理过期快照
     * <p>快照用于 RESTART_LIMIT 告警的滑动时间窗口计算。</p>
     */
    private void snapshotPodRestartCounts() {
        try {
            List<Map<String, Object>> pods = k8sMetricsClient.listPodStatus(k8sClientHolder.getEffectiveNamespace());
            Date now = new Date();

            // 批量构建快照实体，一次 saveBatch 替代 N 次 INSERT
            List<PodRestartSnapshotEntity> snapshots =
                    pods.stream()
                            .filter(pod -> pod.get("name") != null && pod.get("namespace") != null)
                            .map(pod -> {
                                PodRestartSnapshotEntity entity = new PodRestartSnapshotEntity();
                                entity.setPodName((String) pod.get("name"));
                                entity.setNamespace((String) pod.get("namespace"));
                                Object rc = pod.get("restartCount");
                                entity.setRestartCount(rc instanceof Number n ? n.intValue() : 0);
                                entity.setRecordedAt(now);
                                return entity;
                            })
                            .toList();

            podRestartSnapshotDaoService.saveSnapshotBatch(snapshots);
            log.debug("[StatusSync] 已批量保存 {} 个 Pod 重启快照", snapshots.size());

            // 清理超过保留时间的旧快照
            Date cutoff = Date.from(Instant.now().minusSeconds(SNAPSHOT_RETENTION_HOURS * 3600L));
            podRestartSnapshotDaoService.pruneOlderThan(cutoff);

        } catch (Exception e) {
            log.warn("[StatusSync] Pod 重启快照保存失败", e);
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // K8s 状态解析
    // ──────────────────────────────────────────────────────────────────────

    private String resolveStatusFromK8s(DeploymentRecordEntity record) {
        WorkloadType workloadType = generatorRegistry.resolveWorkloadType(
                record.getTemplateKey(), record.getConfigJson());
        String name = record.getInstanceName();
        String ns   = record.getNamespace();
        return switch (workloadType) {
            case JOB          -> k8sClientFacade.getJobStatus(name, ns);
            case STATEFUL_SET -> k8sClientFacade.getStatefulSetStatus(name, ns);
            default           -> k8sClientFacade.getDeploymentStatusEnum(name, ns);
        };
    }
}
