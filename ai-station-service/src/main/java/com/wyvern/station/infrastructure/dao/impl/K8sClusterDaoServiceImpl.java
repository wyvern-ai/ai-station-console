package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.K8sClusterDaoService;
import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.wyvern.station.infrastructure.dao.mapper.K8sClusterMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

/**
 * 功能说明：K8s 集群 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Service
public class K8sClusterDaoServiceImpl extends ServiceImpl<K8sClusterMapper, K8sClusterEntity>
        implements K8sClusterDaoService {

    @Override
    public List<K8sClusterEntity> listAllOrdered() {
        return list(new LambdaQueryWrapper<K8sClusterEntity>()
                .orderByDesc(K8sClusterEntity::getActive)
                .orderByAsc(K8sClusterEntity::getName));
    }

    @Override
    public Optional<K8sClusterEntity> findActive() {
        K8sClusterEntity entity = getOne(new LambdaQueryWrapper<K8sClusterEntity>()
                .eq(K8sClusterEntity::getActive, true)
                .last("LIMIT 1"));
        return Optional.ofNullable(entity);
    }

    @Override
    public Optional<K8sClusterEntity> findById(Long id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(getById(id));
    }

    @Override
    public boolean existsByName(String name, Long excludeId) {
        LambdaQueryWrapper<K8sClusterEntity> wrapper = new LambdaQueryWrapper<K8sClusterEntity>()
                .eq(K8sClusterEntity::getName, name);
        if (excludeId != null) {
            wrapper.ne(K8sClusterEntity::getId, excludeId);
        }
        return count(wrapper) > 0;
    }

    /**
     * 激活目标集群并将其他集群标记为非活跃；整个动作在同一事务中完成，
     * 避免出现多条 {@code active = true} 的并发中间态。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markActive(Long id) {
        update(null, new LambdaUpdateWrapper<K8sClusterEntity>()
                .ne(K8sClusterEntity::getId, id)
                .eq(K8sClusterEntity::getActive, true)
                .set(K8sClusterEntity::getActive, false));
        update(null, new LambdaUpdateWrapper<K8sClusterEntity>()
                .eq(K8sClusterEntity::getId, id)
                .set(K8sClusterEntity::getActive, true));
    }
}
