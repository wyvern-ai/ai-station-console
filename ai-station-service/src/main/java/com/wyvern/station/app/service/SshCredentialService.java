package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.SshCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.SshCredentialResponse;
import com.wyvern.station.infrastructure.dao.entity.SshCredentialEntity;

import java.util.List;

public interface SshCredentialService {

    /**
     * 查询当前用户可见的凭据列表（自己的 PRIVATE + 所有 SHARED），按名称排序。
     *
     * @return 凭据响应 VO 列表（不含 secret 等敏感字段）
     */
    List<SshCredentialResponse> listVisible();

    /**
     * 根据 ID 查询凭据（不含 secret）。当前用户须为 owner 或凭据为 SHARED，否则抛 403。
     *
     * @param id 主键
     * @return 凭据响应 VO
     */
    SshCredentialResponse getById(Long id);

    /**
     * 新建 SSH 凭据。secret（密码或私钥）不能为空。
     *
     * @param request 凭据创建请求体
     * @return 创建后的凭据响应 VO
     */
    SshCredentialResponse create(SshCredentialSaveRequest request);

    /**
     * 更新 SSH 凭据。当前用户须为 owner；若 request.secret 为空则保留原值。
     *
     * @param id      主键
     * @param request 凭据更新请求体
     * @return 更新后的凭据响应 VO
     */
    SshCredentialResponse update(Long id, SshCredentialSaveRequest request);

    /**
     * 软删除 SSH 凭据。当前用户须为 owner。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 内部使用：根据 ID 获取含 secret 的完整实体，同时校验调用方对该凭据的访问权限。
     * <p>仅允许凭据 owner 或 SHARED 凭据的任意用户访问；PRIVATE 凭据被其他用户引用时抛 403。
     * 供 WebSocket 端点建立 SSH 连接时调用。</p>
     *
     * @param id             主键
     * @param currentUserId  当前操作用户 ID（来自 WebSocket 握手头）
     * @return SSH 凭据完整实体（含 secret）
     */
    SshCredentialEntity loadEntityWithAccess(Long id, String currentUserId);
}
