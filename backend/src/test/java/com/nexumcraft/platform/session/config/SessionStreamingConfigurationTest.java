package com.nexumcraft.platform.session.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.web.servlet.config.annotation.AsyncSupportConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

class SessionStreamingConfigurationTest {
    @Test
    void providesDedicatedBoundedExecutorForLongLivedStreamingResponses() {
        SessionStreamingConfiguration configuration = new SessionStreamingConfiguration(
                32, 64, 256, 20);

        ThreadPoolTaskExecutor executor = configuration.sessionStreamingTaskExecutor();

        assertThat(executor.getCorePoolSize()).isEqualTo(32);
        assertThat(executor.getMaxPoolSize()).isEqualTo(64);
        assertThat(executor.getThreadPoolExecutor().getQueue().remainingCapacity())
                .isEqualTo(256);
        assertThat(executor.getThreadNamePrefix()).isEqualTo("session-sse-");
        assertThat(executor.getThreadPoolExecutor().getKeepAliveTime(java.util.concurrent.TimeUnit.SECONDS))
                .isEqualTo(20);
    }

    @Test
    void installsDedicatedExecutorForSpringMvcAsyncResponses() {
        SessionStreamingConfiguration configuration = new SessionStreamingConfiguration(
                32, 64, 256, 20);
        ThreadPoolTaskExecutor executor = configuration.sessionStreamingTaskExecutor();
        ExposedAsyncSupportConfigurer configurer = new ExposedAsyncSupportConfigurer();

        WebMvcConfigurer mvcConfigurer = configuration.sessionStreamingMvcConfigurer(executor);
        mvcConfigurer.configureAsyncSupport(configurer);

        assertThat(configurer.taskExecutor()).isSameAs(executor);
        executor.shutdown();
    }

    @Test
    void propagatesAndRestoresMdcForStreamingWorker() throws Exception {
        SessionStreamingConfiguration configuration = new SessionStreamingConfiguration(
                1, 1, 1, 20);
        ThreadPoolTaskExecutor executor = configuration.sessionStreamingTaskExecutor();
        CountDownLatch completed = new CountDownLatch(1);
        String previousTraceId = "previous-trace";
        String workerTraceId = "worker-trace";
        MDC.put("traceId", workerTraceId);

        executor.execute(() -> {
            assertThat(MDC.get("traceId")).isEqualTo(workerTraceId);
            completed.countDown();
        });
        MDC.put("traceId", previousTraceId);

        assertThat(completed.await(2, TimeUnit.SECONDS)).isTrue();
        assertThat(MDC.get("traceId")).isEqualTo(previousTraceId);
        MDC.clear();
        executor.shutdown();
    }

    private static final class ExposedAsyncSupportConfigurer extends AsyncSupportConfigurer {
        private AsyncTaskExecutor taskExecutor() {
            return getTaskExecutor();
        }
    }
}
