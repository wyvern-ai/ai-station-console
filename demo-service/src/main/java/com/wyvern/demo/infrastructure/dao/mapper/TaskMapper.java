package com.wyvern.demo.infrastructure.dao.mapper;

import com.wyvern.demo.infrastructure.dao.entity.TaskEntity;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;

/**
 * 功能说明：任务 Mapper
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Mapper
public interface TaskMapper extends BaseMapper<TaskEntity> {
}
