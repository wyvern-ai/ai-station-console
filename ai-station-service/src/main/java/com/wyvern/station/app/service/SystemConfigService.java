package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.response.SystemConfigResponse;

import java.util.List;

/**
 * 功能说明：系统配置应用服务接口
 *
 * <p>K3s 连接相关的职责已迁移到 {@link K8sClusterService}，本接口仅负责通用的
 * {@code system_config} 键值对维护。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.1
 */
public interface SystemConfigService {

    /**
     * 功能说明：查询所有系统配置项，按配置键升序排列
     *
     * @return 配置列表（VO）
     */
    List<SystemConfigResponse> listAll();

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
}
