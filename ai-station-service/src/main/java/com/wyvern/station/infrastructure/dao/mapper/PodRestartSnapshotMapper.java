package com.wyvern.station.infrastructure.dao.mapper;

import com.wyvern.station.infrastructure.dao.entity.PodRestartSnapshotEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：Pod 重启快照 Mapper
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Mapper
public interface PodRestartSnapshotMapper extends BaseMapper<PodRestartSnapshotEntity> {
}
