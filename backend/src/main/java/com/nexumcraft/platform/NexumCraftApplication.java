package com.nexumcraft.platform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Nexum Craft 业务后端启动入口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootApplication
@ConfigurationPropertiesScan
@EnableScheduling
public class NexumCraftApplication {

    /**
     * 启动 Spring Boot 应用。
     *
     * @param args 启动参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static void main(String[] args) {
        SpringApplication.run(NexumCraftApplication.class, args);
    }
}
