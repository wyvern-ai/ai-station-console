package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.DeploymentRecordEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;
import java.util.Map;

/**
 * 功能说明：部署记录 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface DeploymentRecordDaoService {

    /**
     * 功能说明：分页查询部署记录列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageInfo<DeploymentRecordEntity> selectPage(int page, int size, List<Filter> filters,
                                                String orderBy, String orderDirection);

    /**
     * 功能说明：根据主键查询部署记录
     *
     * @param id 主键 ID
     * @return 实体，不存在时返回 {@code null}
     */
    DeploymentRecordEntity getById(Long id);

    /**
     * 功能说明：根据实例名称和命名空间查询
     *
     * @param instanceName 实例名称
     * @param namespace    命名空间
     * @return 实体，不存在时返回 {@code null}
     */
    DeploymentRecordEntity findByInstanceNameAndNamespace(String instanceName, String namespace);

    /**
     * 功能说明：查询部署记录全量列表（含过滤和排序，不分页）
     *
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 列表结果
     */
    List<DeploymentRecordEntity> selectList(List<Filter> filters, String orderBy, String orderDirection);

    /**
     * 功能说明：查询指定状态集合内的部署记录（用于调度器按状态精确拉取，避免全表扫描）
     *
     * @param statuses 状态列表，不可为空
     * @return 列表结果
     */
    List<DeploymentRecordEntity> findByStatuses(List<String> statuses);

    /**
     * 功能说明：查询指定状态且指定实例类型的部署记录（StatusSyncScheduler 专用，仅同步常驻服务）
     *
     * @param statuses     状态列表
     * @param InstanceTypeEnum 实例类型（SERVICE / JOB_TASK）
     * @return 列表结果
     */
    List<DeploymentRecordEntity> findByStatusesAndInstanceTypeEnum(List<String> statuses, String InstanceTypeEnum);

    /**
     * 功能说明：分页查询 Job 任务列表（instance_type=JOB_TASK），支持实例名模糊匹配
     *
     * @param instanceNameLike 实例名模糊关键字，为空时不过滤
     * @return 列表结果（调用方需在此前设置 PageHelper 分页参数）
     */
    List<DeploymentRecordEntity> findJobTaskPage(String instanceNameLike);

    /**
     * 功能说明：根据模板标识查询部署列表
     *
     * @param templateKey 模板标识
     * @return 列表结果
     */
    List<DeploymentRecordEntity> findByTemplateKey(String templateKey);

    /**
     * 功能说明：按状态值聚合计数，一次 DB 查询返回各状态的数量
     *
     * @param statuses 需要统计的状态列表
     * @return 各状态对应的数量 Map（key=状态值，value=数量）
     */
    Map<String, Long> countGroupByStatus(List<String> statuses);

    /**
     * 功能说明：查询所有部署的总数量
     *
     * @return 总数量
     */
    long countAll();

    /**
     * 功能说明：按实例类型统计数量（SERVICE / JOB_TASK）
     *
     * @param InstanceTypeEnum 实例类型
     * @return 数量
     */
    long countByInstanceTypeEnum(String InstanceTypeEnum);

    /**
     * 功能说明：新增部署记录
     *
     * @param entity 实体
     * @return 插入后（含自增 id）的实体
     */
    DeploymentRecordEntity insert(DeploymentRecordEntity entity);

    /**
     * 功能说明：根据主键更新部署记录
     *
     * @param id     主键 ID
     * @param entity 待更新的实体
     */
    void updateById(Long id, DeploymentRecordEntity entity);

    /**
     * 功能说明：仅更新状态字段
     *
     * @param id     主键 ID
     * @param status 新状态
     */
    void updateStatus(Long id, String status);

    /**
     * 功能说明：根据主键删除部署记录
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);
}
