package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.AlertEventDaoService;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.wyvern.station.infrastructure.dao.mapper.AlertEventMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 功能说明：告警事件 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class AlertEventDaoServiceImpl extends ServiceImpl<AlertEventMapper, AlertEventEntity>
        implements AlertEventDaoService {

    @Override
    public PageInfo<AlertEventEntity> selectPage(int page, int size, List<Filter> filters,
                                                  String orderBy, String orderDirection) {
        PageHelper.startPage(page, size);
        QueryWrapper<AlertEventEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public List<AlertEventEntity> findFiring() {
        return list(new LambdaQueryWrapper<AlertEventEntity>()
                .eq(AlertEventEntity::getStatus, "firing")
                .orderByDesc(AlertEventEntity::getFiredAt));
    }

    @Override
    public long countFiring() {
        return count(new LambdaQueryWrapper<AlertEventEntity>()
                .eq(AlertEventEntity::getStatus, "firing"));
    }

    @Override
    public List<AlertEventEntity> findFiringByRule(Long ruleId) {
        return list(new LambdaQueryWrapper<AlertEventEntity>()
                .eq(AlertEventEntity::getStatus, "firing")
                .eq(AlertEventEntity::getRuleId, ruleId)
                .orderByDesc(AlertEventEntity::getFiredAt));
    }

    @Override
    public AlertEventEntity getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    public AlertEventEntity insert(AlertEventEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public void resolveEvent(Long id) {
        Date now = new Date();
        update(new LambdaUpdateWrapper<AlertEventEntity>()
                .set(AlertEventEntity::getStatus, "resolved")
                .set(AlertEventEntity::getResolvedAt, now)
                .set(AlertEventEntity::getUpdatedAt, now)
                .eq(AlertEventEntity::getId, id));
    }

    @Override
    public void batchResolveEvents(List<Long> ids) {
        Date now = new Date();
        update(new LambdaUpdateWrapper<AlertEventEntity>()
                .set(AlertEventEntity::getStatus, "resolved")
                .set(AlertEventEntity::getResolvedAt, now)
                .set(AlertEventEntity::getUpdatedAt, now)
                .eq(AlertEventEntity::getStatus, "firing")
                .in(AlertEventEntity::getId, ids));
    }
}
