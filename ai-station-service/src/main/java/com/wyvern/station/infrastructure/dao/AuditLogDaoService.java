package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.AuditLogEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 功能说明：操作审计日志 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AuditLogDaoService {

    /**
     * 功能说明：分页查询审计日志列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageInfo<AuditLogEntity> selectPage(int page, int size, List<Filter> filters,
                                         String orderBy, String orderDirection);

    /**
     * 功能说明：新增审计日志
     *
     * @param entity 实体
     * @return 插入后（含自增 id）的实体
     */
    AuditLogEntity insert(AuditLogEntity entity);

    /**
     * 功能说明：根据目标类型和目标 ID 查询审计日志
     *
     * @param targetType 目标类型
     * @param targetId   目标 ID
     * @return 审计日志列表
     */
    List<AuditLogEntity> findByTarget(String targetType, String targetId);
}
