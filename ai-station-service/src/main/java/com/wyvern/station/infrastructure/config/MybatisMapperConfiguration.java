package com.wyvern.station.infrastructure.config;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * 功能说明：MyBatis Mapper 扫描配置，且仅在存在 {@link DataSource} Bean 时生效。
 * <p>将 {@link MapperScan} 与数据源绑定，避免 {@code @WebMvcTest} 等无数据源切片测试启动时
 * 仍扫描并注册 Mapper 导致上下文初始化失败。</p>
 *
 * @author wyvern
 * @since 2026-04-04
 * @version 1.0
 */
@Configuration
@ConditionalOnBean(DataSource.class)
@MapperScan("com.wyvern.station.infrastructure.dao.mapper")
public class MybatisMapperConfiguration {
}
