package com.wyvern.demo.infrastructure.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Date;

/**
 * 功能说明：MyBatis-Plus 配置，注册自动填充处理器
 * <p>INSERT 时自动填充 createdAt/updatedAt，UPDATE 时自动填充 updatedAt</p>
 *
 * @author demo
 * @since 2026-04-14
 * @version 1.0
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 功能说明：注册 MetaObjectHandler，实现 BaseEntity 审计字段的自动填充
     *
     * @return MetaObjectHandler 实例
     */
    @Bean
    public MetaObjectHandler metaObjectHandler() {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                this.strictInsertFill(metaObject, "createdAt", Date.class, new Date());
                this.strictInsertFill(metaObject, "updatedAt", Date.class, new Date());
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                this.strictUpdateFill(metaObject, "updatedAt", Date.class, new Date());
            }
        };
    }
}
