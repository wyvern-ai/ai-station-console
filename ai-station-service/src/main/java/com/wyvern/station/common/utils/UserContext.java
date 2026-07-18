package com.wyvern.station.common.utils;

/**
 * 功能说明：用户上下文工具，使用 ThreadLocal 在同一请求线程中传递当前操作用户信息
 * <p>由 {@code UserContextInterceptor} 从网关转发的请求头（{@code X-User-Id}、{@code X-User-Name}）中读取并写入，
 * 请求结束后调用 {@link #clear()} 清理，防止线程池污染</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
public class UserContext {

    /**
     * 当前请求线程的登录用户信息持有者
     */
    private static final ThreadLocal<LoginUser> USER_HOLDER = new ThreadLocal<>();

    private UserContext() {}

    /**
     * 功能说明：将登录用户信息写入线程上下文
     *
     * @param user 登录用户信息
     */
    public static void setUser(LoginUser user) { USER_HOLDER.set(user); }

    /**
     * 功能说明：将用户 ID 包装为 LoginUser 写入线程上下文
     *
     * @param userId 用户 ID（对应网关读写的 X-User-Id 头）
     */
    public static void setUserId(String userId) { USER_HOLDER.set(new LoginUser(userId, null)); }

    /**
     * 功能说明：获取当前请求线程的完整登录用户信息
     *
     * @return {@link LoginUser} 实例，未设置时返回 {@code null}
     */
    public static LoginUser getUser() { return USER_HOLDER.get(); }

    /**
     * 功能说明：获取当前请求线程的用户 ID（快捷方法）
     * <p>对应网关注入的 {@code X-User-Id} 请求头的值</p>
     *
     * @return 用户 ID，未设置时返回 {@code null}
     */
    public static String getUserId() {
        LoginUser user = USER_HOLDER.get();
        return user != null ? user.userId() : null;
    }

    /**
     * 功能说明：清除当前线程的用户信息，防止线程池场景下的数据污染
     */
    public static void clear() { USER_HOLDER.remove(); }

    /**
     * 功能说明：当前登录用户信息载体
     *
     * @param userId   用户 ID，来自网关注入的 X-User-Id 请求头
     * @param userName 用户显示名称，来自网关注入的 X-User-Name 请求头，可为 {@code null}
     */
    public record LoginUser(String userId, String userName) {}
}
