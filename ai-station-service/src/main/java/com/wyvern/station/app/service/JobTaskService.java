package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.DeploymentCreateRequest;
import com.wyvern.station.adapter.vo.request.JobTaskRunRequest;
import com.wyvern.station.adapter.vo.response.JobExecutionResponse;
import com.wyvern.station.adapter.vo.response.JobTaskDetailResponse;
import com.wyvern.station.adapter.vo.response.JobTaskResponse;
import com.wyvern.station.common.response.PageResponse;

import java.util.List;

/**
 * 功能说明：Job 任务管理服务接口
 *
 * <p>Job 任务的生命周期分为两个阶段：</p>
 * <ol>
 *   <li><b>发布（注册）</b>：将 Job 模板配置存入数据库，不向 k3s 提交任何资源</li>
 *   <li><b>触发执行</b>：由外部业务服务调用触发接口，生成带唯一后缀的 k3s Job，
 *       每次触发产生独立的执行记录</li>
 * </ol>
 *
 * @author wyvern
 * @since 2026-04-03
 * @version 1.0
 */
public interface JobTaskService {

    /**
     * 功能说明：发布 Job 任务（仅存库，不提交 k3s）
     *
     * @param request 发布请求（复用 DeploymentCreateRequest，replicas 字段忽略）
     * @return Job 任务详情 VO
     */
    JobTaskDetailResponse publish(DeploymentCreateRequest request);

    /**
     * 功能说明：触发 Job 任务执行（向 k3s 提交 Job 对象并创建执行记录）
     *
     * @param id      任务 ID
     * @param request 业务输入参数（可选，不传则沿用发布时默认配置）
     * @return 本次执行记录 VO
     */
    JobExecutionResponse run(Long id, JobTaskRunRequest request);

    /**
     * 功能说明：删除 Job 任务定义（DB 删除，不操作 k3s）
     *
     * @param id 任务 ID
     */
    void delete(Long id);

    /**
     * 功能说明：分页查询 Job 任务列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param instanceNameLike 实例名模糊匹配（可为 null）
     * @return 分页结果
     */
    PageResponse<JobTaskResponse> getPage(int page, int size, String instanceNameLike);

    /**
     * 功能说明：获取 Job 任务详情（含最近执行记录）
     *
     * @param id 任务 ID
     * @return 详情 VO
     */
    JobTaskDetailResponse getById(Long id);

    /**
     * 功能说明：查询指定 Job 任务的所有执行记录
     *
     * @param id 任务 ID
     * @return 执行记录列表（按创建时间倒序）
     */
    List<JobExecutionResponse> listExecutions(Long id);

    /**
     * 功能说明：同步单次执行记录状态（从 k3s 查询 Job 最新状态）
     *
     * @param executionId 执行记录 ID
     * @return 最新状态字符串
     */
    String syncExecutionStatus(Long executionId);
}
