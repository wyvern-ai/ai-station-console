package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.AuditLogFilter;
import com.wyvern.station.adapter.vo.response.AuditLogMetaResponse;
import com.wyvern.station.adapter.vo.response.AuditLogResponse;
import com.wyvern.station.common.response.PageResponse;

/**
 * 功能说明：审计日志应用服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AuditLogService {

    /**
     * 功能说明：获取审计日志筛选元数据（操作对象类型 & 操作类型枚举列表）
     *
     * @return 包含 targetTypes 与 operations 的元数据 VO
     */
    AuditLogMetaResponse getMeta();

    /**
     * 功能说明：分页查询审计日志
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filter         过滤条件（targetType、operation 等）
     * @param orderBy        排序字段
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageResponse<AuditLogResponse> getPage(int page, int size, AuditLogFilter filter,
                                           String orderBy, String orderDirection);
}
