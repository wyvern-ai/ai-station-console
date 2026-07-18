package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.AppTemplateCreateRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateCopyRequest;
import com.wyvern.station.adapter.vo.request.AppTemplateFilter;
import com.wyvern.station.adapter.vo.request.AppTemplateUpdateRequest;
import com.wyvern.station.adapter.vo.response.AppTemplateMetaResponse;
import com.wyvern.station.adapter.vo.response.AppTemplateResponse;
import com.wyvern.station.common.response.PageResponse;

import java.util.List;

/**
 * 功能说明：应用模板服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AppTemplateService {

    /**
     * 功能说明：获取应用模板筛选元数据（状态 / 分类 / 类型枚举列表）
     *
     * @return 包含 statuses、categories、templateTypes 的元数据 VO
     */
    AppTemplateMetaResponse getMeta();

    /**
     * 功能说明：根据主键查询应用模板
     *
     * @param id 主键 ID
     * @return AppTemplateResponse 响应 VO
     */
    AppTemplateResponse getById(Long id);

    /**
     * 功能说明：根据 templateKey 查询应用模板
     *
     * @param templateKey 模板标识
     * @return AppTemplateResponse 响应 VO
     */
    AppTemplateResponse getByTemplateKey(String templateKey);

    /**
     * 功能说明：分页查询应用模板列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @param filter         过滤条件
     * @return 分页结果
     */
    PageResponse<AppTemplateResponse> getPage(int page, int size, String orderBy,
                                               String orderDirection, AppTemplateFilter filter);

    /**
     * 功能说明：查询所有启用的应用模板列表（市场展示）
     *
     * @return 启用的模板列表
     */
    List<AppTemplateResponse> listActive();

    /**
     * 功能说明：创建应用模板
     *
     * @param request 创建请求
     * @return 创建后的响应 VO
     */
    AppTemplateResponse create(AppTemplateCreateRequest request);

    /**
     * 功能说明：更新应用模板
     *
     * @param id      主键 ID
     * @param request 更新请求
     */
    void update(Long id, AppTemplateUpdateRequest request);

    /**
     * 功能说明：变更应用模板状态（启用/禁用）
     *
     * @param id     主键 ID
     * @param status 目标状态：active / inactive
     */
    void changeStatus(Long id, String status);

    /**
     * 功能说明：根据主键删除应用模板
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);

    /**
     * 功能说明：复制应用模板，基于已有模板快速生成新模板
     *
     * @param id      源模板主键 ID
     * @param request 复制请求（新 templateKey、名称、类型）
     * @return 复制后的新模板响应 VO
     */
    AppTemplateResponse copy(Long id, AppTemplateCopyRequest request);

    /**
     * 功能说明：从 classpath 内置模板目录同步模板数据
     *
     * @param force true=强制覆盖已存在的内置模板（用于修正旧数据）；false=只插入不存在的
     * @return 本次处理（新增+更新）的模板数量
     */
    int syncBuiltinTemplates(boolean force);
}
