package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.BuildPipelineDaoService;
import com.wyvern.station.infrastructure.dao.entity.BuildPipelineEntity;
import com.wyvern.station.infrastructure.dao.mapper.BuildPipelineMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class BuildPipelineDaoServiceImpl extends ServiceImpl<BuildPipelineMapper, BuildPipelineEntity>
        implements BuildPipelineDaoService {

    @Override
    public void insert(BuildPipelineEntity entity) {
        baseMapper.insert(entity);
    }

    @Override
    public void updateEntity(BuildPipelineEntity entity) {
        baseMapper.updateById(entity);
    }

    @Override
    public Optional<BuildPipelineEntity> findById(Long id) {
        return Optional.ofNullable(getById(id));
    }

    @Override
    public PageInfo<BuildPipelineEntity> page(int page, int size) {
        PageHelper.startPage(page, size);
        LambdaQueryWrapper<BuildPipelineEntity> q = new LambdaQueryWrapper<BuildPipelineEntity>()
                .orderByDesc(BuildPipelineEntity::getCreatedAt);
        return new PageInfo<>(baseMapper.selectList(q));
    }

    @Override
    public List<BuildPipelineEntity> findByIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return super.listByIds(ids);
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public void lockById(Long id) {
        try {
            getOne(new LambdaQueryWrapper<BuildPipelineEntity>()
                    .select(BuildPipelineEntity::getId)
                    .eq(BuildPipelineEntity::getId, id)
                    .last("FOR UPDATE"));
        } catch (Exception e) {
            // SQLite 不支持 FOR UPDATE；单实例下写操作已串行，安全忽略
            log.debug("[BuildPipeline] lockById 不支持（可能为 SQLite），忽略: {}", e.getMessage());
        }
    }

    @Override
    public boolean existsByName(String name) {
        return count(new LambdaQueryWrapper<BuildPipelineEntity>()
                .eq(BuildPipelineEntity::getName, name)) > 0;
    }
}
