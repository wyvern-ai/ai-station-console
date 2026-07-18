package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.SshCredentialDaoService;
import com.wyvern.station.infrastructure.dao.entity.SshCredentialEntity;
import com.wyvern.station.infrastructure.dao.mapper.SshCredentialMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class SshCredentialDaoServiceImpl
        extends ServiceImpl<SshCredentialMapper, SshCredentialEntity>
        implements SshCredentialDaoService {

    @Override
    public List<SshCredentialEntity> listVisible(String currentUserId) {
        return list(new LambdaQueryWrapper<SshCredentialEntity>()
                .and(w -> w
                        .eq(SshCredentialEntity::getVisibility, "SHARED")
                        .or()
                        .eq(SshCredentialEntity::getCreatedBy, currentUserId)
                )
                .orderByAsc(SshCredentialEntity::getName));
    }

    @Override
    public Optional<SshCredentialEntity> findById(Long id) {
        return Optional.ofNullable(getById(id));
    }

    @Override
    public void insert(SshCredentialEntity entity) {
        baseMapper.insert(entity);
    }

    @Override
    public void updateEntity(SshCredentialEntity entity) {
        baseMapper.updateById(entity);
    }

    @Override
    public void softDeleteById(Long id) {
        SshCredentialEntity e = new SshCredentialEntity();
        e.setId(id);
        e.setDelFlag(1);
        baseMapper.updateById(e);
    }
}
