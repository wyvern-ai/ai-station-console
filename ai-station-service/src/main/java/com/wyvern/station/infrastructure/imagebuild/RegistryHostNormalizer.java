package com.wyvern.station.infrastructure.imagebuild;

import org.springframework.util.StringUtils;

import java.net.URI;

/**
 * 功能说明：将用户输入的 Registry 地址规范为「主机[:端口]」形式，供 docker config、Kaniko destination 等使用。
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
public final class RegistryHostNormalizer {

    private RegistryHostNormalizer() {
    }

    /**
     * 功能说明：解析并归一化 Registry URL，去掉协议与路径，仅保留主机名；若 URI 含非默认端口则附加 {@code :port}。
     * <p>无协议前缀时按 {@code https://} 补全后解析；解析失败时回退为去除 {@code http(s)://} 前缀与尾部斜杠的字符串。</p>
     *
     * @param registryUrl 用户配置的 Harbor/Registry 根地址，可为空
     * @return {@code host} 或 {@code host:port}；输入为空时返回空字符串
     */
    public static String normalizeHost(String registryUrl) {
        if (!StringUtils.hasText(registryUrl)) {
            return "";
        }
        String u = registryUrl.trim();
        try {
            if (!u.contains("://")) {
                u = "https://" + u;
            }
            URI uri = URI.create(u);
            String host = uri.getHost();
            if (!StringUtils.hasText(host)) {
                return registryUrl.replaceAll("^/+|/+$", "");
            }
            int port = uri.getPort();
            if (port > 0) {
                return host + ":" + port;
            }
            return host;
        } catch (Exception e) {
            return registryUrl.replaceAll("^https?://", "").replaceAll("/+$", "");
        }
    }
}
