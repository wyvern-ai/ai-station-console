package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.PodRestartSnapshotDaoService;
import com.wyvern.station.infrastructure.dao.entity.PodRestartSnapshotEntity;
import com.wyvern.station.infrastructure.dao.mapper.PodRestartSnapshotMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 功能说明：Pod 重启快照 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
public class PodRestartSnapshotDaoServiceImpl
        extends ServiceImpl<PodRestartSnapshotMapper, PodRestartSnapshotEntity>
        implements PodRestartSnapshotDaoService {

    @Override
    public void saveSnapshot(String podName, String namespace, int restartCount) {
        PodRestartSnapshotEntity entity = new PodRestartSnapshotEntity();
        entity.setPodName(podName);
        entity.setNamespace(namespace);
        entity.setRestartCount(restartCount);
        entity.setRecordedAt(new Date());
        save(entity);
    }

    @Override
    public Optional<PodRestartSnapshotEntity> findOldestInWindow(String podName, String namespace, Date sinceTime) {
        List<PodRestartSnapshotEntity> records = list(
                new LambdaQueryWrapper<PodRestartSnapshotEntity>()
                        .eq(PodRestartSnapshotEntity::getPodName, podName)
                        .eq(PodRestartSnapshotEntity::getNamespace, namespace)
                        .ge(PodRestartSnapshotEntity::getRecordedAt, sinceTime)
                        .orderByAsc(PodRestartSnapshotEntity::getRecordedAt)
                        .last("LIMIT 1")
        );
        return records.isEmpty() ? Optional.empty() : Optional.of(records.get(0));
    }

    @Override
    public void saveSnapshotBatch(List<PodRestartSnapshotEntity> items) {
        if (items == null || items.isEmpty()) {
            return;
        }
        saveBatch(items);
    }

    @Override
    public Map<String, PodRestartSnapshotEntity> findOldestPerPodInWindow(String namespace, Date sinceTime) {
        // 一次性加载命名空间内窗口时间段内的所有快照，按时间升序
        // 对每个 Pod 保留最早一条即为基准值
        List<PodRestartSnapshotEntity> records = list(
                new LambdaQueryWrapper<PodRestartSnapshotEntity>()
                        .eq(PodRestartSnapshotEntity::getNamespace, namespace)
                        .ge(PodRestartSnapshotEntity::getRecordedAt, sinceTime)
                        .orderByAsc(PodRestartSnapshotEntity::getRecordedAt)
        );
        Map<String, PodRestartSnapshotEntity> result = new HashMap<>();
        for (PodRestartSnapshotEntity record : records) {
            // 复合键 "namespace/podName" 与调用方保持一致，避免跨命名空间同名 Pod 快照覆盖
            String key = record.getNamespace() + "/" + record.getPodName();
            result.putIfAbsent(key, record);
        }
        return result;
    }

    @Override
    public void pruneOlderThan(Date cutoff) {
        remove(new LambdaQueryWrapper<PodRestartSnapshotEntity>()
                .lt(PodRestartSnapshotEntity::getRecordedAt, cutoff));
    }
}
