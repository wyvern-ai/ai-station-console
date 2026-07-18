package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.AlertRuleCreateRequest;
import com.wyvern.station.adapter.vo.request.AlertRuleUpdateRequest;
import com.wyvern.station.adapter.vo.response.AlertEventResponse;
import com.wyvern.station.adapter.vo.response.AlertMetaResponse;
import com.wyvern.station.adapter.vo.response.AlertRuleResponse;
import com.wyvern.station.common.response.PageResponse;

import java.util.List;

/**
 * 功能说明：告警服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AlertService {

    /**
     * 功能说明：获取告警模块筛选元数据（告警级别 & 规则类型枚举列表）
     *
     * @return 包含 levels 和 ruleTypes 的元数据 VO
     */
    AlertMetaResponse getMeta();

    /**
     * 功能说明：分页查询告警规则列表
     *
     * @param page           页码
     * @param size           每页大小
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @return 分页结果
     */
    PageResponse<AlertRuleResponse> getRulesPage(int page, int size, String orderBy, String orderDirection);

    /**
     * 功能说明：根据主键获取告警规则
     *
     * @param id 主键 ID
     * @return 告警规则 VO
     */
    AlertRuleResponse getRuleById(Long id);

    /**
     * 功能说明：创建告警规则
     *
     * @param request 创建请求
     * @return 创建后的告警规则 VO
     */
    AlertRuleResponse createRule(AlertRuleCreateRequest request);

    /**
     * 功能说明：更新告警规则（规则类型不可修改）
     *
     * @param id      主键 ID
     * @param request 更新请求
     * @return 更新后的告警规则 VO
     */
    AlertRuleResponse updateRule(Long id, AlertRuleUpdateRequest request);

    /**
     * 功能说明：切换告警规则启用/禁用状态
     *
     * @param id      主键 ID
     * @param enabled 是否启用
     */
    void toggleRule(Long id, boolean enabled);

    /**
     * 功能说明：删除告警规则
     *
     * @param id 主键 ID
     */
    void deleteRule(Long id);

    /**
     * 功能说明：分页查询告警事件列表
     *
     * @param page           页码
     * @param size           每页大小
     * @param statusFilter   状态过滤（firing/resolved/null=全部）
     * @param orderBy        排序字段
     * @param orderDirection 排序方向
     * @return 分页结果
     */
    PageResponse<AlertEventResponse> getEventsPage(int page, int size, String statusFilter,
                                                    String orderBy, String orderDirection);

    /**
     * 功能说明：查询所有活跃告警事件
     *
     * @return 活跃告警事件列表
     */
    List<AlertEventResponse> listFiringEvents();

    /**
     * 功能说明：手动恢复告警事件
     *
     * @param id 事件 ID
     */
    void resolveEvent(Long id);

    /**
     * 功能说明：批量手动恢复告警事件
     *
     * @param ids 事件 ID 列表（仅 firing 状态的事件会被更新）
     */
    void batchResolveEvents(List<Long> ids);
}
