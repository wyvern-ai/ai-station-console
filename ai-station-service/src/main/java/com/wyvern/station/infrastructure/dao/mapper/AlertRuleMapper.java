package com.wyvern.station.infrastructure.dao.mapper;

import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：告警规则 Mapper 接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Mapper
public interface AlertRuleMapper extends BaseMapper<AlertRuleEntity> {
}
