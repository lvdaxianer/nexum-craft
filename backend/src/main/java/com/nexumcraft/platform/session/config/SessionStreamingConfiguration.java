package com.nexumcraft.platform.session.config;

import java.util.Map;
import java.util.concurrent.ThreadPoolExecutor;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 长连接响应使用的独立异步执行器配置。 */
@Configuration(proxyBeanMethods = false)
public class SessionStreamingConfiguration {
    private final int corePoolSize;
    private final int maxPoolSize;
    private final int queueCapacity;
    private final int keepAliveSeconds;

    public SessionStreamingConfiguration(
            @Value("${nexum.session.streaming.executor.core-size:32}") int corePoolSize,
            @Value("${nexum.session.streaming.executor.max-size:64}") int maxPoolSize,
            @Value("${nexum.session.streaming.executor.queue-capacity:256}") int queueCapacity,
            @Value("${nexum.session.streaming.executor.keep-alive-seconds:20}")
            int keepAliveSeconds) {
        if (corePoolSize < 1 || maxPoolSize < corePoolSize || queueCapacity < 1
                || keepAliveSeconds < 1) {
            throw new IllegalArgumentException("SSE 执行器容量配置无效");
        }
        this.corePoolSize = corePoolSize;
        this.maxPoolSize = maxPoolSize;
        this.queueCapacity = queueCapacity;
        this.keepAliveSeconds = keepAliveSeconds;
    }

    @Bean(name = "sessionStreamingTaskExecutor")
    public ThreadPoolTaskExecutor sessionStreamingTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(corePoolSize);
        executor.setMaxPoolSize(maxPoolSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setKeepAliveSeconds(keepAliveSeconds);
        executor.setAllowCoreThreadTimeOut(false);
        executor.setThreadNamePrefix("session-sse-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.setTaskDecorator(this::decorateWithMdc);
        executor.initialize();
        return executor;
    }

    @Bean
    public WebMvcConfigurer sessionStreamingMvcConfigurer(
            @Qualifier("sessionStreamingTaskExecutor") AsyncTaskExecutor executor) {
        return new WebMvcConfigurer() {
            @Override
            public void configureAsyncSupport(AsyncSupportConfigurer configurer) {
                configurer.setTaskExecutor(executor);
                configurer.setDefaultTimeout(0L);
            }
        };
    }

    private Runnable decorateWithMdc(Runnable task) {
        Map<String, String> captured = MDC.getCopyOfContextMap();
        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            try {
                if (captured == null) {
                    MDC.clear();
                } else {
                    MDC.setContextMap(captured);
                }
                task.run();
            } finally {
                if (previous == null) {
                    MDC.clear();
                } else {
                    MDC.setContextMap(previous);
                }
            }
        };
    }
}
