package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface HarborRegistryDaoService {

    List<HarborRegistryEntity> listAllOrderByName();

    Optional<HarborRegistryEntity> findById(Long id);

    /**
     * 功能说明：批量按主键查询 Harbor 注册表，用于消除列表页 N+1 查询
     *
     * @param ids 主键 ID 列表
     * @return 各注册表实体 Map，key 为 id
     */
    Map<Long, HarborRegistryEntity> findByIds(List<Long> ids);

    Optional<HarborRegistryEntity> findDefault();

    void insert(HarborRegistryEntity entity);

    void updateEntity(HarborRegistryEntity entity);

    void deleteById(Long id);

    void clearDefaultExcept(Long id);
}
