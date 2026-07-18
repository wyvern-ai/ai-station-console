package com.wyvern.station.infrastructure.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 功能说明：线程池统一配置
 *
 * <p>遵循阿里巴巴开发规范：线程池必须显式配置核心线程数、最大线程数、
 * 等待队列容量和拒绝策略，禁止使用 Executors 工厂方法。</p>
 *
 * @author wyvern
 * @since 2026-03-27
 * @version 1.0
 */
@Configuration
public class ThreadPoolConfig {

    /**
     * 功能说明：Pod 日志流线程池
     *
     * <p>每个 SSE 日志连接占用一个线程持续读取 K8s log stream（I/O 密集型长连接）。
     * 站点并发查看日志的用户数量有限，20 线程上限足够覆盖峰值场景。</p>
     *
     * <ul>
     *   <li>corePoolSize = 5：常驻线程</li>
     *   <li>maxPoolSize = 20：上限，超出则新连接进入等待队列</li>
     *   <li>queueCapacity = 10：有界队列，防止线程数无限增长</li>
     *   <li>CallerRunsPolicy：队列满时由调用方线程执行，提供自然反压</li>
     * </ul>
     */
    @Bean(name = "logStreamExecutor")
    public Executor logStreamExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(10);
        executor.setThreadNamePrefix("log-stream-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setKeepAliveSeconds(30);
        executor.initialize();
        return executor;
    }

    /**
     * 功能说明：K8s 状态同步线程池
     *
     * <p>用途：{@link com.wyvern.station.adapter.schedule.StatusSyncScheduler}
     * 并发查询多个部署实例的 K8s 实时运行状态（I/O 密集型）。</p>
     *
     * <ul>
     *   <li>corePoolSize = 5：常驻线程覆盖日常并发量</li>
     *   <li>maxPoolSize = 10：I/O 密集但单站点规模有限，10 线程足以覆盖峰值</li>
     *   <li>queueCapacity = 50：有界队列，与边缘站点最大部署规模对齐</li>
     *   <li>keepAliveSeconds = 60：非核心线程及核心线程空闲回收时间</li>
     *   <li>CallerRunsPolicy：队列满时由调用方线程（主线程）执行，提供自然反压</li>
     * </ul>
     */
    @Bean(name = "k8sSyncExecutor")
    public Executor k8sSyncExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(50);
        executor.setThreadNamePrefix("k8s-sync-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setKeepAliveSeconds(60);
        executor.setAllowCoreThreadTimeOut(true);
        executor.initialize();
        return executor;
    }
}
