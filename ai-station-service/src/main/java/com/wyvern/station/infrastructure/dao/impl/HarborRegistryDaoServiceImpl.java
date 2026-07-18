package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.HarborRegistryDaoService;
import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;
import com.wyvern.station.infrastructure.dao.mapper.HarborRegistryMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class HarborRegistryDaoServiceImpl extends ServiceImpl<HarborRegistryMapper, HarborRegistryEntity>
        implements HarborRegistryDaoService {

    @Override
    public List<HarborRegistryEntity> listAllOrderByName() {
        return list(new LambdaQueryWrapper<HarborRegistryEntity>().orderByAsc(HarborRegistryEntity::getName));
    }

    @Override
    public Optional<HarborRegistryEntity> findById(Long id) {
        return Optional.ofNullable(getById(id));
    }

    @Override
    public Optional<HarborRegistryEntity> findDefault() {
        return Optional.ofNullable(getOne(new LambdaQueryWrapper<HarborRegistryEntity>()
                .eq(HarborRegistryEntity::getDefaultFlag, true)
                .last("LIMIT 1")));
    }

    @Override
    public Map<Long, HarborRegistryEntity> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return listByIds(ids).stream()
                .collect(Collectors.toMap(HarborRegistryEntity::getId, e -> e));
    }

    @Override
    public void insert(HarborRegistryEntity entity) {
        baseMapper.insert(entity);
    }

    @Override
    public void updateEntity(HarborRegistryEntity entity) {
        baseMapper.updateById(entity);
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public void clearDefaultExcept(Long id) {
        LambdaUpdateWrapper<HarborRegistryEntity> uw = new LambdaUpdateWrapper<HarborRegistryEntity>()
                .set(HarborRegistryEntity::getDefaultFlag, false)
                .eq(HarborRegistryEntity::getDefaultFlag, true);
        if (id != null) {
            uw.ne(HarborRegistryEntity::getId, id);
        }
        update(uw);
    }
}
