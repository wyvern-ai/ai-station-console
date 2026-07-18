package com.wyvern.station.infrastructure.dao.impl;

import com.wyvern.station.infrastructure.dao.JobExecutionRecordDaoService;
import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;
import com.wyvern.station.infrastructure.dao.mapper.JobExecutionRecordMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

/**
 * 功能说明：Job 任务执行记录 DAO 服务实现
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
@Service
public class JobExecutionRecordDaoServiceImpl
        extends ServiceImpl<JobExecutionRecordMapper, JobExecutionRecordEntity>
        implements JobExecutionRecordDaoService {

    @Override
    public JobExecutionRecordEntity insert(JobExecutionRecordEntity entity) {
        baseMapper.insert(entity);
        return entity;
    }

    @Override
    public JobExecutionRecordEntity getById(Long id) {
        return baseMapper.selectById(id);
    }

    @Override
    public List<JobExecutionRecordEntity> findByJobTaskId(Long jobTaskId) {
        return list(new LambdaQueryWrapper<JobExecutionRecordEntity>()
                .eq(JobExecutionRecordEntity::getJobTaskId, jobTaskId)
                .orderByDesc(JobExecutionRecordEntity::getCreatedAt));
    }

    @Override
    public List<JobExecutionRecordEntity> findByStatuses(List<String> statuses) {
        return list(new LambdaQueryWrapper<JobExecutionRecordEntity>()
                .in(JobExecutionRecordEntity::getStatus, statuses));
    }

    @Override
    public void updateStatus(Long id, String status) {
        update(new LambdaUpdateWrapper<JobExecutionRecordEntity>()
                .set(JobExecutionRecordEntity::getStatus, status)
                .set(JobExecutionRecordEntity::getUpdatedAt, new Date())
                .eq(JobExecutionRecordEntity::getId, id));
    }

    @Override
    public void updateById(Long id, JobExecutionRecordEntity entity) {
        entity.setId(id);
        baseMapper.updateById(entity);
    }
}
