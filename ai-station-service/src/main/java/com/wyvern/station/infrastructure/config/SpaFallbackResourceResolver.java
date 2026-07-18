package com.wyvern.station.infrastructure.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.Resource;
import org.springframework.lang.NonNull;
import org.springframework.web.servlet.resource.ResourceResolver;
import org.springframework.web.servlet.resource.ResourceResolverChain;

import java.util.List;

/**
 * 功能说明：单页应用（SPA）history 模式的静态资源回退
 *
 * <p>在 {@code classpath:/static/} 下找不到与请求路径对应的物理文件时，改为提供 {@code index.html}，
 * 由浏览器端 Vue Router 解析路径，避免在后端枚举前端路由。</p>
 *
 * <p>带扩展名且非 {@code .html} 的路径（如缺失的 {@code .js/.css}）仍返回 404，避免误吞静态资源错误。</p>
 *
 * @author wyvern
 * @since 2026-03-31
 * @version 1.0
 */
public class SpaFallbackResourceResolver implements ResourceResolver {

    @Override
    public Resource resolveResource(HttpServletRequest request, @NonNull String requestPath,
                                      @NonNull List<? extends Resource> locations,
                                      @NonNull ResourceResolverChain chain) {
        Resource resource = chain.resolveResource(request, requestPath, locations);
        if (resource != null) {
            return resource;
        }
        if (!shouldFallbackToIndex(requestPath)) {
            return null;
        }
        return chain.resolveResource(request, "index.html", locations);
    }

    /**
     * 功能说明：判断是否为「无前缀物理文件」的 SPA 路径，应对 {@code index.html}
     *
     * @param requestPath 资源相对路径（不含 context-path）
     * @return 应对 index 时为 true
     */
    private boolean shouldFallbackToIndex(String requestPath) {
        if (requestPath == null) {
            return false;
        }
        // 访问「/」时 requestPath 为空字符串，必须回退到 index.html，否则首页 404
        if (requestPath.isEmpty() || "/".equals(requestPath)) {
            return true;
        }
        int slash = requestPath.lastIndexOf('/');
        String lastSegment = slash >= 0 ? requestPath.substring(slash + 1) : requestPath;
        if (!lastSegment.contains(".")) {
            return true;
        }
        return lastSegment.endsWith(".html");
    }

    @Override
    public String resolveUrlPath(String resourcePath, @NonNull List<? extends Resource> locations,
                                   @NonNull ResourceResolverChain chain) {
        return chain.resolveUrlPath(resourcePath, locations);
    }
}
