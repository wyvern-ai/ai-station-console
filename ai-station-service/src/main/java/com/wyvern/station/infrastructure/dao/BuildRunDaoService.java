package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.BuildRunEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 功能说明：构建运行记录 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
public interface BuildRunDaoService {

    /**
     * 功能说明：新增构建运行记录
     *
     * @param entity 实体
     */
    void insert(BuildRunEntity entity);

    /**
     * 功能说明：根据主键更新构建运行记录
     *
     * @param entity 待更新的实体
     */
    void updateEntity(BuildRunEntity entity);

    /**
     * 功能说明：根据主键查询构建运行记录
     *
     * @param id 主键 ID
     * @return 实体 Optional，不存在时为空
     */
    Optional<BuildRunEntity> findById(Long id);

    /**
     * 功能说明：分页查询指定流水线的运行记录列表，按创建时间倒序
     *
     * @param pipelineId 流水线主键 ID
     * @param page       页码（从 1 开始）
     * @param size       每页大小
     * @return 分页结果
     */
    PageInfo<BuildRunEntity> pageByPipeline(Long pipelineId, int page, int size);

    /**
     * 功能说明：根据上下文下载令牌查询构建运行记录
     *
     * @param token 上下文下载令牌
     * @return 实体 Optional，不存在时为空
     */
    Optional<BuildRunEntity> findByContextToken(String token);

    /**
     * 功能说明：查询处于指定状态集合内的运行记录列表
     *
     * @param statuses 状态列表，不可为空
     * @return 列表结果
     */
    List<BuildRunEntity> listByStatusIn(List<String> statuses);

    /**
     * 功能说明：统计处于指定状态集合内的运行记录总数，避免全量加载（用于并发上限检查）
     *
     * @param statuses 状态列表，不可为空
     * @return 记录总数
     */
    long countByStatusIn(List<String> statuses);

    /**
     * 功能说明：统计指定流水线中处于特定状态集合内的运行记录数（用于删除前检查）
     *
     * @param pipelineId 流水线主键 ID
     * @param statuses   状态列表，不可为空
     * @return 记录数
     */
    long countByPipelineIdAndStatusIn(Long pipelineId, List<String> statuses);

    /**
     * 功能说明：统计指定流水线的运行记录总数
     *
     * @param pipelineId 流水线主键 ID
     * @return 记录总数
     */
    int countRunsByPipeline(Long pipelineId);

    /**
     * 功能说明：批量查询各流水线的最新运行记录，用于流水线列表页消除 N+1 查询
     *
     * @param pipelineIds 流水线主键 ID 列表
     * @return 各流水线最新运行记录 Map，key 为 pipeline_id
     */
    Map<Long, BuildRunEntity> findLatestRunByPipelineIds(List<Long> pipelineIds);

    /**
     * 功能说明：批量统计各流水线的运行记录总数，用于流水线列表页消除 N+1 查询
     *
     * @param pipelineIds 流水线主键 ID 列表
     * @return 各流水线运行记录总数 Map，key 为 pipeline_id
     */
    Map<Long, Integer> countByPipelineIds(List<Long> pipelineIds);

    /**
     * 功能说明：分页查询所有成功且有完整镜像引用的运行记录，按完成时间倒序
     * <p>用于镜像选取弹窗，支持跨流水线查看所有可用镜像（含历史版本）。
     * 基础条件（status=SUCCEEDED、full_image_reference 非空）由实现层固定追加，
     * 额外用户过滤条件通过 {@code filters} 参数传入。</p>
     *
     * @param page    页码（从 1 开始）
     * @param size    每页大小
     * @param filters 额外过滤条件列表，可为空
     * @return 分页结果
     */
    PageInfo<BuildRunEntity> pageSucceeded(int page, int size, List<Filter> filters);

    /**
     * 功能说明：根据主键删除构建运行记录
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);

    /**
     * 功能说明：删除指定流水线下的所有运行记录
     *
     * @param pipelineId 流水线主键 ID
     */
    void deleteByPipelineId(Long pipelineId);
}
