package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.common.filter.QueryWrapperBuilder;
import com.wyvern.station.infrastructure.dao.AppTemplateDaoService;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.wyvern.station.infrastructure.dao.mapper.AppTemplateMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 功能说明：应用模板 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class AppTemplateDaoServiceImpl extends ServiceImpl<AppTemplateMapper, AppTemplateEntity>
        implements AppTemplateDaoService {

    @Override
    public PageInfo<AppTemplateEntity> selectPage(int page, int size, List<Filter> filters,
                                                   String orderBy, String orderDirection) {
        PageHelper.startPage(page, size);
        QueryWrapper<AppTemplateEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return new PageInfo<>(baseMapper.selectList(wrapper));
    }

    @Override
    public List<AppTemplateEntity> selectList(List<Filter> filters, String orderBy, String orderDirection) {
        QueryWrapper<AppTemplateEntity> wrapper = QueryWrapperBuilder.buildQuery(filters);
        QueryWrapperBuilder.sort(wrapper, orderBy, orderDirection);
        return baseMapper.selectList(wrapper);
    }

    @Override
    public AppTemplateEntity getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    public AppTemplateEntity findByTemplateKey(String templateKey) {
        return getOne(new LambdaQueryWrapper<AppTemplateEntity>()
                .eq(AppTemplateEntity::getTemplateKey, templateKey));
    }

    @Override
    public List<AppTemplateEntity> findByTemplateKeys(List<String> templateKeys) {
        if (templateKeys == null || templateKeys.isEmpty()) {
            return List.of();
        }
        return list(new LambdaQueryWrapper<AppTemplateEntity>()
                .in(AppTemplateEntity::getTemplateKey, templateKeys));
    }

    @Override
    public AppTemplateEntity insert(AppTemplateEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public List<AppTemplateEntity> insertBatch(List<AppTemplateEntity> entities) {
        saveBatch(entities);
        return entities;
    }

    @Override
    public void updateById(Long id, AppTemplateEntity entity) {
        entity.setId(id);
        baseMapper.updateById(entity);
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public void deleteBatch(List<Long> ids) {
        baseMapper.deleteBatchIds(ids);
    }
}
