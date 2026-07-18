package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.AlertRuleDaoService;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import com.wyvern.station.infrastructure.dao.mapper.AlertRuleMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 功能说明：告警规则 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class AlertRuleDaoServiceImpl extends ServiceImpl<AlertRuleMapper, AlertRuleEntity>
        implements AlertRuleDaoService {

    @Override
    public PageInfo<AlertRuleEntity> selectPage(int page, int size, List<Filter> filters,
                                                 String orderBy, String orderDirection) {
        PageHelper.startPage(page, size);
        QueryWrapper<AlertRuleEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public List<AlertRuleEntity> findAllEnabled() {
        return list(new LambdaQueryWrapper<AlertRuleEntity>()
                .eq(AlertRuleEntity::getEnabled, true));
    }

    @Override
    public AlertRuleEntity getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    public AlertRuleEntity insert(AlertRuleEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public void updateById(Long id, AlertRuleEntity entity) {
        entity.setId(id);
        baseMapper.updateById(entity);
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public AlertRuleEntity findByName(String name) {
        return getOne(new LambdaQueryWrapper<AlertRuleEntity>()
                .eq(AlertRuleEntity::getName, name)
                .last("LIMIT 1"));
    }
}
