package com.wyvern.station.infrastructure.config;

import com.wyvern.station.common.enumeration.DeploymentExceptionEnum;
import com.wyvern.station.common.exception.HttpMessageException;
import com.wyvern.station.common.utils.UserContext;
import com.wyvern.station.infrastructure.k8s.ClusterScope;
import com.wyvern.station.infrastructure.k8s.K8sClientHolder;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;

import java.util.Date;

/**
 * 功能说明：MyBatis-Plus 配置
 *
 * <p>主要职责：</p>
 * <ol>
 *   <li>注册 {@link MetaObjectHandler}：
 *     <ul>
 *       <li>自动填充 BaseEntity 的审计字段（createdAt / updatedAt / createdBy / updatedBy）；</li>
 *       <li>在 INSERT 时对"带 clusterId 字段的实体"做 fail-fast —— 若当前没有活跃集群直接抛
 *           {@link IllegalStateException}，避免产生无法被租户拦截器再次查询到的孤儿数据。</li>
 *     </ul>
 *   </li>
 *   <li>注册 {@link MybatisPlusInterceptor}，通过 {@link TenantLineInnerInterceptor}
 *       对 {@link ClusterScope#SCOPED_TABLES} 中的业务表做"多集群数据隔离"：
 *       {@code SELECT / UPDATE / DELETE} 自动追加 {@code WHERE cluster_id = ?}。
 *       离线时 tenantId 取 {@link ClusterScope#OFFLINE_SENTINEL}，
 *       使得读/改/删命中 0 行但不抛异常，业务层做降级展示。</li>
 * </ol>
 *
 * <p>为什么 INSERT 走 MetaObjectHandler 做 fail-fast，而不是在 TenantLineHandler 里：
 * TenantLineHandler.getTenantId() 对 SELECT/UPDATE/DELETE/INSERT 统一返回，无法区分语句类型；
 * 若在此处抛异常会连带破坏"离线也能打开监控总览页"的读路径。
 * 因此我们把写路径的防护前移到 MetaObjectHandler：只有当实体带 clusterId 字段（即业务表）时才检查，
 * 这样写失败得足够早，读仍可容忍。</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 2.1
 */
@Configuration
public class MybatisPlusConfig {

    /**
     * 功能说明：注册 MetaObjectHandler，实现审计字段自动填充 + 业务表 INSERT 的 cluster_id 前置校验
     *
     * @param k8sClientHolderProvider 延迟解析 K8sClientHolder，规避启动期循环依赖
     * @return MetaObjectHandler 实例
     */
    @Bean
    public MetaObjectHandler metaObjectHandler(ObjectProvider<K8sClientHolder> k8sClientHolderProvider) {
        return new MetaObjectHandler() {
            @Override
            public void insertFill(MetaObject metaObject) {
                this.strictInsertFill(metaObject, "createdAt", Date.class, new Date());
                this.strictInsertFill(metaObject, "updatedAt", Date.class, new Date());
                String currentUser = UserContext.getUserId();
                if (currentUser != null) {
                    this.strictInsertFill(metaObject, "createdBy", String.class, currentUser);
                    this.strictInsertFill(metaObject, "updatedBy", String.class, currentUser);
                }
                // 只对"业务表实体"（即声明了 clusterId 字段的实体）做 cluster_id 处理；
                // 其他实体（模板、凭据、审计日志、k8s_cluster 本身）不受影响。
                if (metaObject.hasGetter("clusterId")) {
                    K8sClientHolder holder = k8sClientHolderProvider.getIfAvailable();
                    Long activeId = (holder != null) ? holder.getActiveClusterId() : null;
                    if (activeId == null) {
                        // 离线写入是明确的业务错误：没有活跃集群却在业务表上 INSERT，
                        // 写下去的数据 cluster_id 会落到 OFFLINE_SENTINEL(-1)，一旦恢复活跃集群就永远查不回来。
                        // 所以直接 fail-fast，用业务异常抛出，GlobalExceptionHandler 会转成 502。
                        throw new HttpMessageException(HttpStatus.BAD_GATEWAY,
                                DeploymentExceptionEnum.K8S_CONNECTION_FAILED,
                                "当前没有活跃的 K8s 集群，无法写入业务数据（"
                                        + metaObject.getOriginalObject().getClass().getSimpleName()
                                        + "），请先在集群连接页面激活一个集群");
                    }
                    if (metaObject.getValue("clusterId") == null) {
                        this.strictInsertFill(metaObject, "clusterId", Long.class, activeId);
                    }
                }
            }

            @Override
            public void updateFill(MetaObject metaObject) {
                this.strictUpdateFill(metaObject, "updatedAt", Date.class, new Date());
                String currentUser = UserContext.getUserId();
                if (currentUser != null) {
                    this.strictUpdateFill(metaObject, "updatedBy", String.class, currentUser);
                }
            }
        };
    }

    /**
     * 功能说明：注册多集群数据隔离拦截器
     *
     * <p>对 {@link ClusterScope#SCOPED_TABLES} 清单内的所有 SQL 追加 {@code cluster_id} 条件；
     * 不在清单内的表（模板、凭据、审计日志等）不受影响。</p>
     *
     * <p>离线（没有活跃集群）语义：tenantId 取 {@link ClusterScope#OFFLINE_SENTINEL}（-1），
     * 使 SELECT/UPDATE/DELETE 命中 0 行；INSERT 场景由 {@link #metaObjectHandler} 前置拦截抛异常，
     * 不会走到这里。</p>
     *
     * @param k8sClientHolderProvider 延迟解析 K8sClientHolder
     * @return MybatisPlusInterceptor Bean
     */
    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(ObjectProvider<K8sClientHolder> k8sClientHolderProvider) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        interceptor.addInnerInterceptor(new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                K8sClientHolder holder = k8sClientHolderProvider.getIfAvailable();
                Long id = (holder != null) ? holder.getActiveClusterId() : null;
                return new LongValue(id != null ? id : ClusterScope.OFFLINE_SENTINEL);
            }

            @Override
            public String getTenantIdColumn() {
                return ClusterScope.CLUSTER_ID_COLUMN;
            }

            @Override
            public boolean ignoreTable(String tableName) {
                return !ClusterScope.isScoped(tableName);
            }
        }));
        return interceptor;
    }
}
