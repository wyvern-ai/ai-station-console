package com.wyvern.station.infrastructure.imagebuild;

import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.net.URISyntaxException;

/**
 * 功能说明：公开 Git 克隆地址的校验与规范化工具类。
 * <p>仅允许无用户信息的 {@code https} URL，供「粘贴 HTTPS 即构建」与 {@code ls-remote} 使用；
 * 校验失败时抛出 {@link HttpMessageException}（{@code 400} + {@link CommonExceptionEnum#BAD_REQUEST}），与控制器层约定一致。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public final class PublicGitUrlSupport {

    private PublicGitUrlSupport() {
    }

    /**
     * 功能说明：将用户输入规范为可安全用于匿名 {@code git clone} 的 HTTPS ASCII 地址。
     * <p>若省略协议，则补全为 {@code https://}；拒绝非 HTTPS、缺少主机、URL 内嵌 {@code userInfo} 等情形。</p>
     *
     * @param raw 用户粘贴的克隆地址，可为 {@code https://host/path.git} 或 {@code host/path.git}
     * @return 规范化后的 {@code https} URL（{@link URI#toASCIIString()}）
     * @throws HttpMessageException 当地址为空、无法解析、协议非 HTTPS、缺少主机、含用户名密码片段，或重建 URI 语法非法时，
     *                              状态码为 {@link HttpStatus#BAD_REQUEST}，{@code details} 为中文说明
     */
    public static String normalizePublicHttpsUrl(String raw) {
        if (!StringUtils.hasText(raw)) {
            throw badRequest("Git 克隆地址不能为空");
        }
        String t = raw.trim();
        if (!t.contains("://")) {
            t = "https://" + t;
        }
        final URI uri;
        try {
            uri = URI.create(t);
        } catch (Exception e) {
            throw badRequest("无效的 Git URL：" + e.getMessage());
        }
        if (uri.getScheme() == null || !"https".equalsIgnoreCase(uri.getScheme())) {
            throw badRequest("直接粘贴构建仅支持 https 克隆地址；SSH 请使用已保存凭据");
        }
        if (!StringUtils.hasText(uri.getHost())) {
            throw badRequest("Git URL 缺少主机名");
        }
        if (StringUtils.hasText(uri.getUserInfo())) {
            throw badRequest("请勿在地址中嵌入用户名或密码；私有仓库请在「凭据」中配置后选择已保存仓库");
        }
        try {
            return new URI("https", null, uri.getHost(), uri.getPort(), uri.getPath(), uri.getQuery(), uri.getFragment())
                    .toASCIIString();
        } catch (URISyntaxException e) {
            throw badRequest("无法规范化 Git URL：" + e.getMessage());
        }
    }

    private static HttpMessageException badRequest(String details) {
        return new HttpMessageException(HttpStatus.BAD_REQUEST, CommonExceptionEnum.BAD_REQUEST, details);
    }
}
