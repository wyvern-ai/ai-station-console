package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.GitCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.GitCredentialResponse;
import com.wyvern.station.adapter.vo.response.GitRefsResponse;
import com.wyvern.station.app.service.GitCredentialService;
import com.wyvern.station.common.enumeration.GitAuthTypeEnum;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.GitRepositoryCredentialDaoService;
import com.wyvern.station.infrastructure.dao.entity.GitRepositoryCredentialEntity;
import com.wyvern.station.infrastructure.imagebuild.GitRefsLister;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 功能说明：Git 仓库凭据应用服务实现。
 * <p>对应接口 {@link com.wyvern.station.app.service.GitCredentialService}。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class GitCredentialServiceImpl implements GitCredentialService {

    private final GitRepositoryCredentialDaoService gitRepositoryCredentialDaoService;
    private final GitRefsLister gitRefsLister;

    @Override
    public List<GitCredentialResponse> listAll() {
        return gitRepositoryCredentialDaoService.listAllOrderByName().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public GitCredentialResponse getById(Long id) {
        GitRepositoryCredentialEntity e = gitRepositoryCredentialDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        return toResponse(e);
    }

    @Override
    @Transactional
    public GitCredentialResponse create(GitCredentialSaveRequest request) {
        GitAuthTypeEnum auth = GitAuthTypeEnum.fromString(request.getAuthType());
        if (auth.isSsh()) {
            if (!StringUtils.hasText(request.getSshPrivateKey())) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                        "SSH 方式新建凭据须填写私钥");
            }
        } else {
            if (!StringUtils.hasText(request.getToken())) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                        "HTTPS 方式新建凭据须填写 Token 或密码");
            }
        }
        if (request.isDefaultFlag()) {
            gitRepositoryCredentialDaoService.clearDefaultExcept(null);
        }
        GitRepositoryCredentialEntity e = new GitRepositoryCredentialEntity();
        e.setName(request.getName().trim());
        e.setGitUrl(request.getGitUrl().trim());
        e.setAuthType(auth.name());
        if (auth.isSsh()) {
            e.setSecret(request.getSshPrivateKey().trim());
            e.setSshPassphrase(trimToNull(request.getSshPassphrase()));
            e.setUsername(null);
        } else {
            e.setSecret(request.getToken());
            e.setUsername(trimToNull(request.getUsername()));
            e.setSshPassphrase(null);
        }
        e.setDefaultFlag(request.isDefaultFlag());
        gitRepositoryCredentialDaoService.insert(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public GitCredentialResponse update(Long id, GitCredentialSaveRequest request) {
        GitRepositoryCredentialEntity e = gitRepositoryCredentialDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        if (request.isDefaultFlag()) {
            gitRepositoryCredentialDaoService.clearDefaultExcept(id);
        }
        GitAuthTypeEnum auth = GitAuthTypeEnum.fromString(request.getAuthType());
        String prev = e.getAuthType() != null ? e.getAuthType() : GitAuthTypeEnum.HTTPS.name();

        e.setName(request.getName().trim());
        e.setGitUrl(request.getGitUrl().trim());
        e.setAuthType(auth.name());

        if (auth.isSsh()) {
            e.setUsername(null);
            if (StringUtils.hasText(request.getSshPrivateKey())) {
                e.setSecret(request.getSshPrivateKey().trim());
            } else if (!GitAuthTypeEnum.SSH.name().equalsIgnoreCase(prev)) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                        "切换到 SSH 须填写私钥，或在已保存 SSH 凭据上仅改名称/URL 时请保持认证方式不变");
            }
            if (request.getSshPassphrase() != null) {
                e.setSshPassphrase(trimToNull(request.getSshPassphrase()));
            }
        } else {
            e.setSshPassphrase(null);
            e.setUsername(trimToNull(request.getUsername()));
            if (StringUtils.hasText(request.getToken())) {
                e.setSecret(request.getToken());
            } else if (GitAuthTypeEnum.SSH.name().equalsIgnoreCase(prev)) {
                throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                        "切换到 HTTPS 须填写 Token/密码");
            }
        }

        e.setDefaultFlag(request.isDefaultFlag());
        gitRepositoryCredentialDaoService.updateEntity(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (gitRepositoryCredentialDaoService.findById(id).isEmpty()) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
        }
        gitRepositoryCredentialDaoService.deleteById(id);
    }

    @Override
    public GitRefsResponse listRefs(Long id) {
        GitRepositoryCredentialEntity cred = gitRepositoryCredentialDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        GitRefsLister.GitRefsResult r = gitRefsLister.listRefsCached(cred, 60_000L);
        GitRefsResponse resp = new GitRefsResponse();
        resp.setBranches(r.branches());
        resp.setTags(r.tags());
        return resp;
    }

    /**
     * 功能说明：将仅含空白字符的串规范为 {@code null}。
     *
     * @param s 原始串
     * @return trim 后非空或 {@code null}
     */
    private static String trimToNull(String s) {
        if (!StringUtils.hasText(s)) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    /**
     * 功能说明：将持久化实体转为 API 响应。
     * <p>{@code authType} 与库中存储字符串一致，原样透出。</p>
     *
     * @param e 实体
     * @return 响应 VO
     */
    private GitCredentialResponse toResponse(GitRepositoryCredentialEntity e) {
        GitCredentialResponse r = new GitCredentialResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setGitUrl(e.getGitUrl());
        r.setAuthType(e.getAuthType() != null ? e.getAuthType() : GitAuthTypeEnum.HTTPS.name());
        r.setUsername(e.getUsername());
        r.setDefaultFlag(Boolean.TRUE.equals(e.getDefaultFlag()));
        return r;
    }
}
