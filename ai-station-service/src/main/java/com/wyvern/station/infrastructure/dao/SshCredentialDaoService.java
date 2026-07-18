package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.SshCredentialEntity;

import java.util.List;
import java.util.Optional;

public interface SshCredentialDaoService {

    /**
     * 查询当前用户可见的凭据（自己的 PRIVATE + 所有 SHARED），按名称排序
     *
     * @param currentUserId 当前用户 ID
     * @return 凭据实体列表
     */
    List<SshCredentialEntity> listVisible(String currentUserId);

    /**
     * 根据 ID 查询凭据
     *
     * @param id 主键
     * @return 凭据实体（可能为空）
     */
    Optional<SshCredentialEntity> findById(Long id);

    void insert(SshCredentialEntity entity);

    void updateEntity(SshCredentialEntity entity);

    /**
     * 软删除（更新 del_flag = 1）
     *
     * @param id 主键
     */
    void softDeleteById(Long id);
}
