package com.wyvern.station.infrastructure.dao.mapper;

import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：Job 任务执行记录 Mapper 接口
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Mapper
public interface JobExecutionRecordMapper extends BaseMapper<JobExecutionRecordEntity> {
}
