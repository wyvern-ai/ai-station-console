package com.wyvern.station.infrastructure.dao;

import com.wyvern.station.common.filter.Filter;
import com.wyvern.station.infrastructure.dao.entity.AppTemplateEntity;
import com.github.pagehelper.PageInfo;

import java.util.List;

/**
 * 功能说明：应用模板 DAO 服务接口
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
public interface AppTemplateDaoService {

    /**
     * 功能说明：分页查询应用模板列表
     *
     * @param page           页码（从 1 开始）
     * @param size           每页大小
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 分页结果
     */
    PageInfo<AppTemplateEntity> selectPage(int page, int size, List<Filter> filters,
                                           String orderBy, String orderDirection);

    /**
     * 功能说明：查询应用模板全量列表（含过滤和排序，不分页）
     *
     * @param filters        过滤条件列表
     * @param orderBy        排序字段名
     * @param orderDirection 排序方向（asc/desc）
     * @return 列表结果
     */
    List<AppTemplateEntity> selectList(List<Filter> filters, String orderBy, String orderDirection);

    /**
     * 功能说明：根据主键查询应用模板
     *
     * @param id 主键 ID
     * @return 实体，不存在时返回 {@code null}
     */
    AppTemplateEntity getById(Long id);

    /**
     * 功能说明：根据 templateKey 查询应用模板
     *
     * @param templateKey 模板标识
     * @return 实体，不存在时返回 {@code null}
     */
    AppTemplateEntity findByTemplateKey(String templateKey);

    /**
     * 功能说明：批量根据 templateKey 列表查询已存在的模板，用于避免 N+1 查询
     *
     * @param templateKeys templateKey 列表
     * @return 已存在的模板列表（顺序不保证）
     */
    List<AppTemplateEntity> findByTemplateKeys(List<String> templateKeys);

    /**
     * 功能说明：新增应用模板
     *
     * @param entity 实体
     * @return 插入后（含自增 id）的实体
     */
    AppTemplateEntity insert(AppTemplateEntity entity);

    /**
     * 功能说明：批量新增应用模板
     *
     * @param entities 实体列表
     * @return 插入后的实体列表
     */
    List<AppTemplateEntity> insertBatch(List<AppTemplateEntity> entities);

    /**
     * 功能说明：根据主键更新应用模板
     *
     * @param id     主键 ID
     * @param entity 待更新的实体
     */
    void updateById(Long id, AppTemplateEntity entity);

    /**
     * 功能说明：根据主键删除应用模板
     *
     * @param id 主键 ID
     */
    void deleteById(Long id);

    /**
     * 功能说明：批量删除应用模板
     *
     * @param ids 主键 ID 列表
     */
    void deleteBatch(List<Long> ids);
}
