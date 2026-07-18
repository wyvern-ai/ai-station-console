package com.wyvern.demo.infrastructure.dao.impl;

import com.wyvern.demo.infrastructure.dao.TaskDaoService;
import com.wyvern.demo.infrastructure.dao.entity.TaskEntity;
import com.wyvern.demo.infrastructure.dao.mapper.TaskMapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * 功能说明：任务数据访问服务实现
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Service
public class TaskDaoServiceImpl extends ServiceImpl<TaskMapper, TaskEntity> implements TaskDaoService {
}
