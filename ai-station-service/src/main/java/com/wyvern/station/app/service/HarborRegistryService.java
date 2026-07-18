package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.HarborRegistrySaveRequest;
import com.wyvern.station.adapter.vo.response.HarborRegistryResponse;

import java.util.List;

/**
 * 功能说明：Harbor（OCI）镜像仓配置的查询、创建、更新与删除。
 * <p>密码或 Token 仅通过请求体传入；响应中不包含 Secret。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public interface HarborRegistryService {

    /**
     * 功能说明：列出全部镜像仓配置，按名称排序。
     *
     * @return 配置列表
     */
    List<HarborRegistryResponse> listAll();

    /**
     * 功能说明：按主键查询。
     *
     * @param id 主键
     * @return 配置响应
     */
    HarborRegistryResponse getById(Long id);

    /**
     * 功能说明：新建镜像仓配置记录。
     * <p>若设为默认仓库，会清除其余记录的默认标记。</p>
     *
     * @param request 保存请求（新建须含密码）
     * @return 新建响应
     */
    HarborRegistryResponse create(HarborRegistrySaveRequest request);

    /**
     * 功能说明：更新镜像仓配置记录。
     * <p>请求中密码留空表示不修改已存 Secret。</p>
     *
     * @param id      主键
     * @param request 保存请求
     * @return 更新后响应
     */
    HarborRegistryResponse update(Long id, HarborRegistrySaveRequest request);

    /**
     * 功能说明：删除记录。
     *
     * @param id 主键
     */
    void delete(Long id);
}
