package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.AlertRuleEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 功能说明：告警规则 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AlertRuleDaoService {

    /**
     * 功能说明：分页查询告警规则列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageInfo<AlertRuleEntity> selectPage(int page, int size, List<Filter> filters,
                                         String orderBy, String orderDirection);

    /**
     * 功能说明：查询所有启用的告警规则
     *
     * @return 启用的规则列表
     */
    List<AlertRuleEntity> findAllEnabled();

    /**
     * 功能说明：根据主键查询告警规则
     *
     * @param id 主键 ID
     * @return 实体，不存在时返回 {@code null}
     */
    AlertRuleEntity getById(Long id);

    /**
     * 功能说明：新增告警规则
     *
     * @param entity 实体
     * @return 插入后（含自增 id）的实体
     */
    AlertRuleEntity insert(AlertRuleEntity entity);

    /**
     * 功能说明：根据主键更新告警规则
     *
     * @param id     主键 ID
     * @param entity 待更新的实体
     */
    void updateById(Long id, AlertRuleEntity entity);

    /**
     * 功能说明：根据主键删除告警规则
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);

    /**
     * 功能说明：根据名称查询告警规则（用于创建时重复校验）
     *
     * @param name 规则名称
     * @return 实体，不存在时返回 {@code null}
     */
    AlertRuleEntity findByName(String name);
}
