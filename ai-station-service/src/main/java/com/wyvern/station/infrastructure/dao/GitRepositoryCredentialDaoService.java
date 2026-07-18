package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;

import java.util.List;
import java.util.Optional;

public interface GitRepositoryCredentialDaoService {

    List<GitRepositoryCredentialEntity> listAllOrderByName();

    Optional<GitRepositoryCredentialEntity> findById(Long id);

    void insert(GitRepositoryCredentialEntity entity);

    void updateEntity(GitRepositoryCredentialEntity entity);

    void deleteById(Long id);

    void clearDefaultExcept(Long id);
}
