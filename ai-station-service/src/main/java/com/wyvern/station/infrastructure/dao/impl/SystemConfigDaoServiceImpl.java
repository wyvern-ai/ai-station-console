package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.SystemConfigDaoService;
import com.wyvern.station.infrastructure.dao.entity.SystemConfigEntity;
import com.wyvern.station.infrastructure.dao.mapper.SystemConfigMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * 功能说明：系统配置 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Service
public class SystemConfigDaoServiceImpl extends ServiceImpl<SystemConfigMapper, SystemConfigEntity>
        implements SystemConfigDaoService {

    @Override
    public List<SystemConfigEntity> listAll() {
        return list(new LambdaQueryWrapper<SystemConfigEntity>()
                .orderByAsc(SystemConfigEntity::getConfigKey));
    }

    @Override
    public boolean existsByKey(String configKey) {
        return count(new LambdaQueryWrapper<SystemConfigEntity>()
                .eq(SystemConfigEntity::getConfigKey, configKey)) > 0;
    }

    @Override
    public void updateByKey(String configKey, String configValue) {
        update(null, new LambdaUpdateWrapper<SystemConfigEntity>()
                .eq(SystemConfigEntity::getConfigKey, configKey)
                .set(SystemConfigEntity::getConfigValue, configValue));
    }

    @Override
    public Optional<String> findValueByKey(String configKey) {
        SystemConfigEntity entity = getOne(new LambdaQueryWrapper<SystemConfigEntity>()
                .eq(SystemConfigEntity::getConfigKey, configKey)
                .last("LIMIT 1"));
        if (entity == null || !org.springframework.util.StringUtils.hasText(entity.getConfigValue())) {
            return Optional.empty();
        }
        return Optional.of(entity.getConfigValue());
    }
}
