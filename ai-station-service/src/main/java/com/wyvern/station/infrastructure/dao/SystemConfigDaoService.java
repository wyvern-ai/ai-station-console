package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.SystemConfigEntity;

import java.util.List;
import java.util.Optional;

/**
 * 功能说明：系统配置 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface SystemConfigDaoService {

    /**
     * 功能说明：查询所有系统配置，按配置键升序排列
     *
     * @return 系统配置列表
     */
    List<SystemConfigEntity> listAll();

    /**
     * 功能说明：判断指定配置键是否存在
     *
     * @param configKey 配置键
     * @return 存在返回 {@code true}，否则返回 {@code false}
     */
    boolean existsByKey(String configKey);

    /**
     * 功能说明：按配置键更新配置值
     *
     * @param configKey   配置键
     * @param configValue 新的配置值
     */
    void updateByKey(String configKey, String configValue);

    /**
     * 功能说明：按配置键查询配置值
     *
     * @param configKey 配置键
     * @return 配置值（Optional），key 不存在或值为空字符串时返回 empty
     */
    Optional<String> findValueByKey(String configKey);
}
