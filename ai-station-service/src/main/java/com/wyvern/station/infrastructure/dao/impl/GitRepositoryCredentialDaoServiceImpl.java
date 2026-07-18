package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.GitRepositoryCredentialDaoService;
import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;
import com.wyvern.station.infrastructure.dao.mapper.GitRepositoryCredentialMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GitRepositoryCredentialDaoServiceImpl extends ServiceImpl<GitRepositoryCredentialMapper, GitRepositoryCredentialEntity>
        implements GitRepositoryCredentialDaoService {

    @Override
    public List<GitRepositoryCredentialEntity> listAllOrderByName() {
        return list(new LambdaQueryWrapper<GitRepositoryCredentialEntity>()
                .orderByAsc(GitRepositoryCredentialEntity::getName));
    }

    @Override
    public Optional<GitRepositoryCredentialEntity> findById(Long id) {
        return Optional.ofNullable(getById(id));
    }

    @Override
    public void insert(GitRepositoryCredentialEntity entity) {
        baseMapper.insert(entity);
    }

    @Override
    public void updateEntity(GitRepositoryCredentialEntity entity) {
        baseMapper.updateById(entity);
    }

    @Override
    public void deleteById(Long id) {
        baseMapper.deleteById(id);
    }

    @Override
    public void clearDefaultExcept(Long id) {
        LambdaUpdateWrapper<GitRepositoryCredentialEntity> uw = new LambdaUpdateWrapper<GitRepositoryCredentialEntity>()
                .set(GitRepositoryCredentialEntity::getDefaultFlag, false)
                .eq(GitRepositoryCredentialEntity::getDefaultFlag, true);
        if (id != null) {
            uw.ne(GitRepositoryCredentialEntity::getId, id);
        }
        update(uw);
    }
}
