package com.wyvern.station.infrastructure.dao.mapper;

import com.wyvern.station.infrastructure.dao.entity.K8sClusterEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：K8s 集群 Mapper
 *
 * @author wyvern
 * @since 2026-04-17
 * @version 1.0
 */
@Mapper
public interface K8sClusterMapper extends BaseMapper<K8sClusterEntity> {
}
