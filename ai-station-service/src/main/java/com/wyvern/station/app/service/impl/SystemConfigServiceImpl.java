package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.response.SystemConfigResponse;
import com.wyvern.station.app.service.SystemConfigService;
import com.wyvern.station.infrastructure.dao.SystemConfigDaoService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 功能说明：系统配置应用服务实现
 *
 * <p>K3s 连接相关逻辑已迁移到 {@link K8sClusterServiceImpl}。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.1
 */
@Service
@RequiredArgsConstructor
public class SystemConfigServiceImpl implements SystemConfigService {

    private final SystemConfigDaoService systemConfigDaoService;

    @Override
    public List<SystemConfigResponse> listAll() {
        return systemConfigDaoService.listAll().stream()
                .map(entity -> {
                    SystemConfigResponse vo = new SystemConfigResponse();
                    vo.setConfigKey(entity.getConfigKey());
                    vo.setConfigValue(entity.getConfigValue());
                    vo.setDescription(entity.getDescription());
                    return vo;
                })
                .toList();
    }

    @Override
    public boolean existsByKey(String configKey) {
        return systemConfigDaoService.existsByKey(configKey);
    }

    @Override
    public void updateByKey(String configKey, String configValue) {
        systemConfigDaoService.updateByKey(configKey, configValue);
    }
}
