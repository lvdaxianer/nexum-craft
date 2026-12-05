package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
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
        return request -> {
            throw new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "Nexum Runtime 会话桥接未配置"));
        };
    }
}
