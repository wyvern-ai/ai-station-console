package com.wyvern.station.infrastructure.advice;

import com.wyvern.station.infrastructure.annotation.ResolveUserName;
import com.wyvern.station.common.response.PageResponse;
import com.wyvern.station.common.utils.UserContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.lang.NonNull;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * 功能说明：响应体用户名解析增强，自动将 VO 中 {@link ResolveUserName} 标注字段的值
 * 由 userId 解析为用户显示名称
 * <p>解析策略（可随鉴权服务接入逐步增强）：</p>
 * <ol>
 *   <li>当前阶段：若 userId 与 {@link UserContext} 中当前请求用户匹配，使用
 *       {@code X-User-Name} 头中的昵称；否则直接返回 userId 作为兜底显示值</li>
 *   <li>鉴权接入后：注入用户查询服务，对页面内所有 userId 批量查询昵称（加本地缓存）</li>
 * </ol>
 *
 * <p>支持以下响应体结构：</p>
 * <ul>
 *   <li>单一 VO 对象（如 {@code BuildRunResponse}）</li>
 *   <li>{@link PageResponse} — 递归处理 {@code items} 列表中的每个元素</li>
 *   <li>{@link Collection} — 递归处理集合中每个元素</li>
 * </ul>
 *
 * @author wyvern
 * @since 2026-04-07
 * @version 1.0
 */
@Slf4j
@RestControllerAdvice
public class UserNameResponseAdvice implements ResponseBodyAdvice<Object> {

    /**
     * 只处理项目内部包，避免对 Spring 框架类做无意义的反射扫描
     */
    private static final String BASE_PACKAGE = "com.wyvern.station";

    @Override
    public boolean supports(@NonNull MethodParameter returnType,
                            @NonNull Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body,
                                  @NonNull MethodParameter returnType,
                                  @NonNull MediaType selectedContentType,
                                  @NonNull Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  @NonNull ServerHttpRequest request,
                                  @NonNull ServerHttpResponse response) {
        if (body != null) {
            try {
                enrich(body);
            } catch (Exception e) {
                log.warn("UserNameResponseAdvice enrich failed: {}", e.getMessage());
            }
        }
        return body;
    }

    /**
     * 功能说明：递归处理响应对象，对 {@link ResolveUserName} 标注字段注入用户显示名称
     *
     * @param obj 待处理的响应体对象
     */
    private void enrich(Object obj) {
        if (obj == null) return;

        if (obj instanceof PageResponse<?> page) {
            if (page.getItems() != null) {
                page.getItems().forEach(this::enrich);
            }
            return;
        }

        if (obj instanceof Collection<?> coll) {
            coll.forEach(this::enrich);
            return;
        }

        String pkg = obj.getClass().getPackageName();
        if (!pkg.startsWith(BASE_PACKAGE)) {
            return;
        }

        List<Field> annotatedFields = collectAnnotatedFields(obj.getClass());
        if (annotatedFields.isEmpty()) return;

        for (Field target : annotatedFields) {
            ResolveUserName ann = target.getAnnotation(ResolveUserName.class);
            String sourceFieldName = ann.sourceField();
            try {
                Field source = findField(obj.getClass(), sourceFieldName);
                if (source == null) continue;
                source.setAccessible(true);
                Object userId = source.get(obj);
                if (!(userId instanceof String uid)) continue;
                target.setAccessible(true);
                target.set(obj, resolveDisplayName(uid));
            } catch (Exception e) {
                log.debug("Failed to resolve field '{}' from '{}': {}", target.getName(), sourceFieldName, e.getMessage());
            }
        }
    }

    /**
     * 功能说明：将 userId 解析为用户显示名称
     * <p>当前阶段：从 {@link UserContext} 中匹配当前请求用户，命中则返回昵称，
     * 未命中或无用户上下文则直接返回 userId 原始值作为兜底</p>
     *
     * @param userId 用户标识（来自实体的 createdBy / updatedBy）
     * @return 用户显示名称，或 userId 本身（兜底）
     */
    private String resolveDisplayName(String userId) {
        UserContext.LoginUser currentUser = UserContext.getUser();
        if (currentUser != null
                && userId.equals(currentUser.userId())
                && currentUser.userName() != null) {
            return currentUser.userName();
        }
        return userId;
    }

    /**
     * 功能说明：收集类及其父类中所有标注了 {@link ResolveUserName} 的字段
     *
     * @param clazz 目标类
     * @return 标注字段列表
     */
    private List<Field> collectAnnotatedFields(Class<?> clazz) {
        List<Field> result = new ArrayList<>();
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            for (Field f : current.getDeclaredFields()) {
                if (f.isAnnotationPresent(ResolveUserName.class) && f.getType() == String.class) {
                    result.add(f);
                }
            }
            current = current.getSuperclass();
        }
        return result;
    }

    /**
     * 功能说明：在类及其父类中按名称查找字段
     *
     * @param clazz     目标类
     * @param fieldName 字段名
     * @return 找到的字段，不存在时返回 {@code null}
     */
    private Field findField(Class<?> clazz, String fieldName) {
        Class<?> current = clazz;
        while (current != null && current != Object.class) {
            try {
                return current.getDeclaredField(fieldName);
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }
}
