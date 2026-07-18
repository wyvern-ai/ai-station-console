package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.SshCredentialSaveRequest;
import com.wyvern.station.adapter.vo.response.SshCredentialResponse;
import com.wyvern.station.app.service.SshCredentialService;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.utils.UserContext;
import com.wyvern.station.infrastructure.dao.SshCredentialDaoService;
import com.wyvern.station.infrastructure.dao.entity.SshCredentialEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 功能说明：SSH 主机凭据应用服务实现
 *
 * @author wyvern
 * @since 2026-04-16
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class SshCredentialServiceImpl implements SshCredentialService {

    private final SshCredentialDaoService sshCredentialDaoService;

    @Override
    public List<SshCredentialResponse> listVisible() {
        String userId = currentUserId();
        return sshCredentialDaoService.listVisible(userId).stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public SshCredentialResponse getById(Long id) {
        SshCredentialEntity e = findAndCheckAccess(id);
        return toResponse(e);
    }

    @Override
    @Transactional
    public SshCredentialResponse create(SshCredentialSaveRequest request) {
        if (!StringUtils.hasText(request.getSecret())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST,
                    "新建凭据时 secret（密码或私钥）不能为空");
        }
        SshCredentialEntity e = new SshCredentialEntity();
        fillEntity(e, request);
        sshCredentialDaoService.insert(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public SshCredentialResponse update(Long id, SshCredentialSaveRequest request) {
        SshCredentialEntity e = findAndCheckAccess(id);
        // fillEntity 内部仅在 secret 非空时才覆写，留空 = 保留原值
        fillEntity(e, request);
        sshCredentialDaoService.updateEntity(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        findAndCheckAccess(id);
        sshCredentialDaoService.softDeleteById(id);
    }

    @Override
    public SshCredentialEntity loadEntityWithAccess(Long id, String currentUserId) {
        SshCredentialEntity e = sshCredentialDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        checkAccess(e, currentUserId);
        return e;
    }

    // ──────────────────────────────────────────────────────────────────────────

    private SshCredentialEntity findAndCheckAccess(Long id) {
        SshCredentialEntity e = sshCredentialDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        checkAccess(e, currentUserId());
        return e;
    }

    /**
     * 校验调用方是否有权访问该凭据。
     * 规则：凭据 owner 或 SHARED 凭据的任意用户可访问；其他情况抛 403。
     *
     * @param entity        被访问的凭据实体
     * @param userId        当前用户 ID
     */
    private void checkAccess(SshCredentialEntity entity, String userId) {
        boolean isOwner = userId != null && userId.equals(entity.getCreatedBy());
        boolean isShared = "SHARED".equals(entity.getVisibility());
        if (!isOwner && !isShared) {
            throw new HttpMessageException(HttpStatus.FORBIDDEN, CommonExceptionEnum.FORBIDDEN);
        }
    }

    private void fillEntity(SshCredentialEntity e, SshCredentialSaveRequest req) {
        e.setName(req.getName().trim());
        e.setHost(req.getHost().trim());
        e.setPort(req.getPort() <= 0 ? 22 : req.getPort());
        e.setUsername(req.getUsername().trim());
        String authType = StringUtils.hasText(req.getAuthType())
                ? req.getAuthType().trim().toUpperCase() : "PASSWORD";
        e.setAuthType(authType);
        if (StringUtils.hasText(req.getSecret())) {
            // 密码字段可以 trim；PEM 私钥不能 trim，否则会截断尾部换行导致 JSch 解析失败
            String secret = "PRIVATE_KEY".equals(authType)
                    ? req.getSecret() : req.getSecret().trim();
            e.setSecret(secret);
        }
        // passphrase 是普通字符串，trim 安全
        e.setPassphrase(StringUtils.hasText(req.getPassphrase()) ? req.getPassphrase().trim() : null);
        e.setVisibility(StringUtils.hasText(req.getVisibility()) ? req.getVisibility().trim().toUpperCase() : "PRIVATE");
    }

    private SshCredentialResponse toResponse(SshCredentialEntity e) {
        SshCredentialResponse r = new SshCredentialResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setHost(e.getHost());
        r.setPort(e.getPort() != null ? e.getPort() : 22);
        r.setUsername(e.getUsername());
        r.setAuthType(e.getAuthType() != null ? e.getAuthType() : "PASSWORD");
        r.setVisibility(e.getVisibility() != null ? e.getVisibility() : "PRIVATE");
        r.setCreatedBy(e.getCreatedBy());
        return r;
    }

    private String currentUserId() {
        return UserContext.getUserId();
    }
}
