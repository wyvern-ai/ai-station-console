package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.AlertEventEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 功能说明：告警事件 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AlertEventDaoService {

    /**
     * 功能说明：分页查询告警事件列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageInfo<AlertEventEntity> selectPage(int page, int size, List<Filter> filters,
                                           String orderBy, String orderDirection);

    /**
     * 功能说明：查询所有 firing 中的事件
     *
     * @return 告警中的事件列表
     */
    List<AlertEventEntity> findFiring();

    /**
     * 功能说明：统计当前 firing 中的事件数量（用于 Dashboard 总览，避免全量加载）
     *
     * @return firing 事件总数
     */
    long countFiring();

    /**
     * 功能说明：查询指定规则下所有 firing 中的事件（用于告警引擎的去重和自动恢复）
     *
     * @param ruleId 规则 ID
     * @return 该规则下告警中的事件列表
     */
    List<AlertEventEntity> findFiringByRule(Long ruleId);

    /**
     * 功能说明：根据主键查询告警事件
     *
     * @param id 主键 ID
     * @return 实体，不存在时返回 {@code null}
     */
    AlertEventEntity getById(Long id);

    /**
     * 功能说明：新增告警事件
     *
     * @param entity 实体
     * @return 插入后（含自增 id）的实体
     */
    AlertEventEntity insert(AlertEventEntity entity);

    /**
     * 功能说明：将事件标记为已恢复
     *
     * @param id 主键 ID
     */
    void resolveEvent(Long id);

    /**
     * 功能说明：批量将 firing 状态的事件标记为已恢复
     *
     * @param ids 主键 ID 列表
     */
    void batchResolveEvents(List<Long> ids);
}
