package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.nio.file.Path;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 未配置 Runtime 桥接时的安全默认实现。 */
@Configuration(proxyBeanMethods = false)
public class UnavailableNexumSessionGateway {
    @Bean
    @ConditionalOnMissingBean(NexumSessionGateway.class)
    NexumSessionGateway fallbackNexumSessionGateway() {
        return new NexumSessionGateway() {
            @Override
            public NexumSessionResult getOrCreate(NexumSessionRequest request) {
                throw unavailable();
            }

            @Override
            public NexumSessionResult fork(String sourceSessionId, Path targetDirectory, String targetName) {
                throw unavailable();
            }

            @Override
            public void syncModels(NexumSessionRequest request) {
                throw unavailable();
            }

            @Override
            public void delete(String sessionId) {
                throw unavailable();
            }

            @Override
            public void cancel(String sessionId) {
                throw unavailable();
            }

            @Override
            public void updatePrompt(String sessionId, NexumSessionRequest request) {
                throw unavailable();
            }

            private ProjectException unavailable() {
                return new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                        Map.of("reason", "Nexum Runtime 会话桥接未配置"));
            }
        };
    }
}
