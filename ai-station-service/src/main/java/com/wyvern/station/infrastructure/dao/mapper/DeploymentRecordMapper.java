package com.wyvern.station.infrastructure.dao.mapper;

import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：部署记录 Mapper 接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Mapper
public interface DeploymentRecordMapper extends BaseMapper<DeploymentRecordEntity> {
}
