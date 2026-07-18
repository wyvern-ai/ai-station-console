package com.wyvern.station.app.service;

import com.wyvern.station.adapter.vo.request.GitCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.GitCredentialResponse;
import com.wyvern.station.adapter.vo.response.GitRefsResponse;

import java.util.List;

/**
 * 功能说明：Git 仓库凭据的查询、创建、更新与删除。
 * <p>支持 HTTPS 与 SSH；响应体中不包含 Token、私钥等敏感字段。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public interface GitCredentialService {

    /**
     * 功能说明：列出全部凭据，按名称排序。
     *
     * @return 凭据列表
     */
    List<GitCredentialResponse> listAll();

    /**
     * 功能说明：按主键查询凭据。
     *
     * @param id 主键
     * @return 凭据响应
     */
    GitCredentialResponse getById(Long id);

    /**
     * 功能说明：新建 Git 仓库凭据。
     * <p>按 HTTPS/SSH 校验必填字段。</p>
     *
     * @param request 保存请求
     * @return 新建后的凭据（无密钥）
     */
    GitCredentialResponse create(GitCredentialSaveRequest request);

    /**
     * 功能说明：更新已有凭据。
     * <p>切换认证方式或更新密钥时按业务规则校验。</p>
     *
     * @param id      主键
     * @param request 保存请求
     * @return 更新后的凭据
     */
    GitCredentialResponse update(Long id, GitCredentialSaveRequest request);

    /**
     * 功能说明：删除凭据。
     *
     * @param id 主键
     */
    void delete(Long id);

    /**
     * 功能说明：列出指定凭据对应远程仓库的分支与 Tag。
     *
     * @param id 凭据主键
     * @return 分支与 Tag 列表
     */
    GitRefsResponse listRefs(Long id);
}
