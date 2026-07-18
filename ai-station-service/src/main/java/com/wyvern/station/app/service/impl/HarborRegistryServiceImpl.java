package com.wyvern.station.app.service.impl;

import com.wyvern.station.adapter.vo.request.HarborRegistrySaveRequest;
import com.wyvern.station.adapter.vo.response.HarborRegistryResponse;
import com.wyvern.station.app.service.HarborRegistryService;
import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.infrastructure.dao.HarborRegistryDaoService;
import com.wyvern.station.infrastructure.dao.entity.HarborRegistryEntity;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 功能说明：Harbor（OCI）镜像仓配置应用服务实现。
 * <p>对应接口 {@link com.wyvern.station.app.service.HarborRegistryService}。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Service
@RequiredArgsConstructor
public class HarborRegistryServiceImpl implements HarborRegistryService {

    private final HarborRegistryDaoService harborRegistryDaoService;

    @Override
    public List<HarborRegistryResponse> listAll() {
        return harborRegistryDaoService.listAllOrderByName().stream()
                .map(this::toResponse)
                .collect(Collectors.toList());
    }

    @Override
    public HarborRegistryResponse getById(Long id) {
        HarborRegistryEntity e = harborRegistryDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        return toResponse(e);
    }

    @Override
    @Transactional
    public HarborRegistryResponse create(HarborRegistrySaveRequest request) {
        if (!StringUtils.hasText(request.getPassword())) {
            throw new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, "新建 Harbor 须填写密码或 Token");
        }
        if (request.isDefaultFlag()) {
            harborRegistryDaoService.clearDefaultExcept(null);
        }
        HarborRegistryEntity e = new HarborRegistryEntity();
        e.setName(request.getName().trim());
        e.setRegistryUrl(request.getRegistryUrl().trim());
        e.setDefaultProjectPrefix(trimToNull(request.getDefaultProjectPrefix()));
        e.setUsername(request.getUsername().trim());
        e.setSecret(request.getPassword());
        e.setDefaultFlag(request.isDefaultFlag());
        harborRegistryDaoService.insert(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public HarborRegistryResponse update(Long id, HarborRegistrySaveRequest request) {
        HarborRegistryEntity e = harborRegistryDaoService.findById(id)
                .orElseThrow(() -> new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND));
        if (request.isDefaultFlag()) {
            harborRegistryDaoService.clearDefaultExcept(id);
        }
        e.setName(request.getName().trim());
        e.setRegistryUrl(request.getRegistryUrl().trim());
        e.setDefaultProjectPrefix(trimToNull(request.getDefaultProjectPrefix()));
        e.setUsername(request.getUsername().trim());
        if (StringUtils.hasText(request.getPassword())) {
            e.setSecret(request.getPassword());
        }
        e.setDefaultFlag(request.isDefaultFlag());
        harborRegistryDaoService.updateEntity(e);
        return toResponse(e);
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (harborRegistryDaoService.findById(id).isEmpty()) {
            throw new HttpMessageException(HttpStatus.NOT_FOUND, CommonExceptionEnum.NOT_FOUND);
        }
        harborRegistryDaoService.deleteById(id);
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
     * <p>不包含 Secret 字段。</p>
     *
     * @param e 实体
     * @return 响应 VO
     */
    private HarborRegistryResponse toResponse(HarborRegistryEntity e) {
        HarborRegistryResponse r = new HarborRegistryResponse();
        r.setId(e.getId());
        r.setName(e.getName());
        r.setRegistryUrl(e.getRegistryUrl());
        r.setDefaultProjectPrefix(e.getDefaultProjectPrefix());
        r.setUsername(e.getUsername());
        r.setDefaultFlag(Boolean.TRUE.equals(e.getDefaultFlag()));
        return r;
    }
}
