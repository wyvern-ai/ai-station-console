package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.infrastructure.dao.entity.JobExecutionRecordEntity;

import java.util.List;

/**
 * 功能说明：Job 任务执行记录 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
public interface JobExecutionRecordDaoService {

    /**
     * 功能说明：新增执行记录
     *
     * @param entity 实体
     * @return 含自增 id 的实体
     */
    JobExecutionRecordEntity insert(JobExecutionRecordEntity entity);

    /**
     * 功能说明：根据主键查询
     *
     * @param id 主键 ID
     * @return 实体，不存在时返回 {@code null}
     */
    JobExecutionRecordEntity getById(Long id);

    /**
     * 功能说明：查询指定 Job 任务的所有执行记录（按创建时间倒序）
     *
     * @param jobTaskId 关联的 deployment_record.id
     * @return 执行记录列表
     */
    List<JobExecutionRecordEntity> findByJobTaskId(Long jobTaskId);

    /**
     * 功能说明：查询处于活跃状态的执行记录（供定时同步使用）
     *
     * @param statuses 活跃状态列表
     * @return 执行记录列表
     */
    List<JobExecutionRecordEntity> findByStatuses(List<String> statuses);

    /**
     * 功能说明：仅更新状态字段
     *
     * @param id     主键 ID
     * @param status 新状态
     */
    void updateStatus(Long id, String status);

    /**
     * 功能说明：更新执行记录（用于回填 completedAt 等字段）
     *
     * @param id     主键 ID
     * @param entity 待更新的实体
     */
    void updateById(Long id, JobExecutionRecordEntity entity);
}
