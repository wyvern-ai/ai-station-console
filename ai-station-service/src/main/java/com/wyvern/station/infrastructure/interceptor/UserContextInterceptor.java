package com.wyvern.station.infrastructure.interceptor;

import com.wyvern.station.common.exception.CommonExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.utils.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 功能说明：用户上下文拦截器，支持鉴权开关
 *
 * <p>行为由 {@code security.auth-enabled} 配置项控制：
 * <ul>
 *   <li><b>true（生产/网关模式）</b>：要求网关注入 {@code X-User-Id} 请求头；
 *       缺少时返回 401</li>
 *   <li><b>false（开发模式，默认）</b>：跳过鉴权校验，使用 {@code security.dev-user-id}
 *       配置的内置身份，方便本地联调</li>
 * </ul>
 * </p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
@Component
public class UserContextInterceptor implements HandlerInterceptor {

    /**
     * 网关注入的用户 ID 请求头名称
     */
    public static final String HEADER_USER_ID = "X-User-Id";

    /**
     * 网关注入的用户显示名称请求头名称
     */
    public static final String HEADER_USER_NAME = "X-User-Name";

    /**
     * 鉴权总开关：true 时强制校验请求头；false 时使用内置开发身份
     */
    @Value("${security.auth-enabled:false}")
    private boolean authEnabled;

    /**
     * 鉴权关闭时使用的默认用户 ID（仅 auth-enabled=false 时生效）
     */
    @Value("${security.dev-user-id:dev-user}")
    private String devUserId;

    /**
     * 鉴权关闭时使用的默认用户显示名（仅 auth-enabled=false 时生效）
     */
    @Value("${security.dev-user-name:开发者}")
    private String devUserName;

    /**
     * 功能说明：请求进入前解析用户身份并写入 ThreadLocal 上下文
     *
     * <p>当 {@code security.auth-enabled=false} 时，直接使用内置开发身份，不做任何校验；
     * 当 {@code security.auth-enabled=true} 时，要求请求携带 {@code X-User-Id} 头，
     * 缺少时返回 401。</p>
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param handler  处理器
     * @return 鉴权通过返回 {@code true}
     */
    @Override
    public boolean preHandle(@NonNull HttpServletRequest request,
                             @NonNull HttpServletResponse response,
                             @NonNull Object handler) {
        if (!authEnabled) {
            // 开发模式：注入内置身份，跳过所有校验
            UserContext.setUser(new UserContext.LoginUser(devUserId, devUserName));
            return true;
        }
        // 生产/网关模式：必须携带网关注入的 X-User-Id 头
        String userId = request.getHeader(HEADER_USER_ID);
        if (!StringUtils.hasText(userId)) {
            log.warn("Rejected [{}] {}: missing {} header",
                    request.getMethod(), request.getRequestURI(), HEADER_USER_ID);
            throw new HttpMessageException(HttpStatus.UNAUTHORIZED, CommonExceptionEnum.UNAUTHORIZED);
        }
        String userName = request.getHeader(HEADER_USER_NAME);
        UserContext.setUser(new UserContext.LoginUser(userId, userName));
        return true;
    }

    /**
     * 功能说明：请求完成后清理 ThreadLocal，防止线程池数据污染
     *
     * @param request  HTTP 请求
     * @param response HTTP 响应
     * @param handler  处理器
     * @param ex       异常，可为 {@code null}
     */
    @Override
    public void afterCompletion(@NonNull HttpServletRequest request,
                                @NonNull HttpServletResponse response,
                                @NonNull Object handler,
                                Exception ex) {
        UserContext.clear();
    }
}
