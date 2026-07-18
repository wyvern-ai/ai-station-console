package com.wyvern.station;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 功能说明：AI Station Service 启动类
 * <p>轻量级 k3s 管理服务，提供可视化的 Kubernetes 资源管理、部署、监控和日志能力</p>
 *
 * @author wyvern
 * @since 2026-03-25
 * @version 1.0
 */
@SpringBootApplication(scanBasePackages = "com.wyvern.station")
@EnableScheduling
public class AiStationServiceApplication {

    /**
     * 功能说明：应用程序入口
     *
     * @param args 命令行参数
     */
    public static void main(String[] args) {
        SpringApplication.run(AiStationServiceApplication.class, args);
    }
}
