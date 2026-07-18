package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.AuditLogDaoService;
import com.wyvern.station.infrastructure.dao.entity.AuditLogEntity;
import com.wyvern.station.infrastructure.dao.mapper.AuditLogMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 功能说明：操作审计日志 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class AuditLogDaoServiceImpl extends ServiceImpl<AuditLogMapper, AuditLogEntity>
        implements AuditLogDaoService {

    @Override
    public PageInfo<AuditLogEntity> selectPage(int page, int size, List<Filter> filters,
                                                String orderBy, String orderDirection) {
        PageHelper.startPage(page, size);
        QueryWrapper<AuditLogEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public AuditLogEntity insert(AuditLogEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public List<AuditLogEntity> findByTarget(String targetType, String targetId) {
        return list(new LambdaQueryWrapper<AuditLogEntity>()
                .eq(AuditLogEntity::getTargetType, targetType)
                .eq(AuditLogEntity::getTargetId, targetId)
                .orderByDesc(AuditLogEntity::getCreatedAt));
    }
}
