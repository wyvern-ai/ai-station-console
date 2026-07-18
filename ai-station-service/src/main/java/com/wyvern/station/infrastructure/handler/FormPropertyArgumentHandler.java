package com.wyvern.station.infrastructure.handler;

import com.wyvern.station.infrastructure.annotation.FormProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import java.beans.PropertyEditorSupport;
import java.lang.reflect.Field;
import java.time.Instant;
import java.util.Arrays;
import java.util.Date;
import java.util.Map;

/**
 * 功能说明：Spring MVC 参数解析器，将 URL 查询参数绑定到 XxxFilter 对象的对应字段
 * <p>触发条件：Controller 方法参数类型的任意字段上存在 {@link FormProperty} 注解</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@Slf4j
public class FormPropertyArgumentHandler implements HandlerMethodArgumentResolver {

    /**
     * 功能说明：判断当前解析器是否支持处理该方法参数
     *
     * @param parameter Controller 方法参数描述符
     * @return {@code true} 表示由本解析器处理
     */
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Arrays.stream(parameter.getParameterType().getDeclaredFields())
            .anyMatch(f -> f.isAnnotationPresent(FormProperty.class));
    }

    /**
     * 功能说明：实例化参数类型，遍历其字段并从 URL 查询参数中绑定对应值
     *
     * @param parameter     Controller 方法参数描述符
     * @param mavContainer  ModelAndViewContainer
     * @param webRequest    当前请求
     * @param binderFactory DataBinder 工厂
     * @return 填充了 URL 参数值的 XxxFilter 实例
     * @throws Exception 实例化失败时抛出
     */
    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) throws Exception {
        Class<?> type = parameter.getParameterType();
        Object instance = type.getDeclaredConstructor().newInstance();
        BeanWrapper wrapper = new BeanWrapperImpl(instance);
        wrapper.registerCustomEditor(Date.class, new PropertyEditorSupport() {
            @Override
            public void setAsText(String text) {
                if (text == null || text.trim().isEmpty()) { setValue(null); return; }
                setValue(Date.from(Instant.parse(text)));
            }
        });
        Map<String, String[]> paramMap = webRequest.getParameterMap();
        for (Field field : type.getDeclaredFields()) {
            FormProperty fp = field.getAnnotation(FormProperty.class);
            String name = fp != null ? fp.value() : field.getName();
            String[] values = paramMap.get(name);
            if (values != null && values.length > 0) {
                try { wrapper.setPropertyValue(field.getName(), values[0]); }
                catch (Exception e) { log.debug("Cannot bind param {} to field {}: {}", name, field.getName(), e.getMessage()); }
            }
        }
        return instance;
    }
}
