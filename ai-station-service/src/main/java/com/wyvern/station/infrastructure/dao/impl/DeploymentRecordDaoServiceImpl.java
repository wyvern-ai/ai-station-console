package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.DeploymentRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.wyvern.station.infrastructure.dao.mapper.DeploymentRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 功能说明：部署记录 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class DeploymentRecordDaoServiceImpl extends ServiceImpl<DeploymentRecordMapper, DeploymentRecordEntity>
        implements DeploymentRecordDaoService {

    @Override
    public PageInfo<DeploymentRecordEntity> selectPage(int page, int size, List<Filter> filters,
                                                        String orderBy, String orderDirection) {
        PageHelper.startPage(page, size);
        QueryWrapper<DeploymentRecordEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public List<DeploymentRecordEntity> selectList(List<Filter> filters, String orderBy, String orderDirection) {
        QueryWrapper<DeploymentRecordEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return baseMapper.selectList(wrapper);
    }

    @Override
    public DeploymentRecordEntity getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    public DeploymentRecordEntity findByInstanceNameAndNamespace(String instanceName, String namespace) {
        return getOne(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .eq(DeploymentRecordEntity::getInstanceName, instanceName)
                .eq(DeploymentRecordEntity::getNamespace, namespace));
    }

    @Override
    public List<DeploymentRecordEntity> findByStatuses(List<String> statuses) {
        return list(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .in(DeploymentRecordEntity::getStatus, statuses));
    }

    @Override
    public List<DeploymentRecordEntity> findByStatusesAndInstanceTypeEnum(List<String> statuses, String InstanceTypeEnum) {
        return list(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .in(DeploymentRecordEntity::getStatus, statuses)
                .eq(DeploymentRecordEntity::getInstanceTypeEnum, InstanceTypeEnum));
    }

    @Override
    public List<DeploymentRecordEntity> findByTemplateKey(String templateKey) {
        return list(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .eq(DeploymentRecordEntity::getTemplateKey, templateKey));
    }

    @Override
    public DeploymentRecordEntity insert(DeploymentRecordEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public void updateById(Long id, DeploymentRecordEntity entity) {
        entity.setId(id);
        baseMapper.updateById(entity);
    }

    @Override
    public void updateStatus(Long id, String status) {
        update(new LambdaUpdateWrapper<DeploymentRecordEntity>()
                .set(DeploymentRecordEntity::getStatus, status)
                .set(DeploymentRecordEntity::getUpdatedAt, new Date())
                .eq(DeploymentRecordEntity::getId, id));
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public Map<String, Long> countGroupByStatus(List<String> statuses) {
        Map<String, Long> result = new HashMap<>();
        if (statuses == null || statuses.isEmpty()) {
            return result;
        }
        baseMapper.selectMaps(
                new QueryWrapper<DeploymentRecordEntity>()
                        .select("status", "COUNT(*) AS cnt")
                        .in("status", statuses)
                        .groupBy("status")
        ).forEach(row -> {
            String status = (String) row.get("status");
            Number cnt    = (Number) row.get("cnt");
            if (status != null && cnt != null) {
                result.put(status, cnt.longValue());
            }
        });
        return result;
    }

    @Override
    public long countAll() {
        return count();
    }

    @Override
    public long countByInstanceTypeEnum(String InstanceTypeEnum) {
        return count(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .eq(DeploymentRecordEntity::getInstanceTypeEnum, InstanceTypeEnum));
    }

    @Override
    public List<DeploymentRecordEntity> findJobTaskPage(String instanceNameLike) {
        return list(new LambdaQueryWrapper<DeploymentRecordEntity>()
                .eq(DeploymentRecordEntity::getInstanceTypeEnum, "JOB_TASK")
                .like(StringUtils.hasText(instanceNameLike),
                        DeploymentRecordEntity::getInstanceName, instanceNameLike)
                .orderByDesc(DeploymentRecordEntity::getCreatedAt));
    }
}
