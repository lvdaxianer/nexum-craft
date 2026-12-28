package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Runtime 会话实现尚未装配时的安全失败默认值。 */
@Configuration(proxyBeanMethods = false)
public class UnavailableConversationSessionRuntimeProvisioner {
    @Bean
    @ConditionalOnMissingBean(ConversationSessionRuntimeProvisioner.class)
    ConversationSessionRuntimeProvisioner fallbackConversationSessionRuntimeProvisioner() {
        return new ConversationSessionRuntimeProvisioner() {
            @Override
            public ProvisionedSession provision(
                    AuthenticatedUser actor, ConversationSessionWorkspace workspace,
                    ConversationSessionCreateRequest request) {
                throw new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                        Map.of("reason", "快速会话 Runtime 桥接未配置"));
            }

            @Override
            public ProvisionedSession fork(
                    AuthenticatedUser actor, ConversationSessionWorkspace sourceWorkspace,
                    ConversationSessionWorkspace targetWorkspace, String sourceRuntimeSessionId) {
                throw new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                        Map.of("reason", "快速会话 Runtime Fork 桥接未配置"));
            }

            @Override
            public ModelSelection syncCurrentModels(
                    AuthenticatedUser actor, ConversationSessionWorkspace workspace,
                    java.util.UUID textModelId, java.util.UUID multimodalModelId) {
                throw new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                        Map.of("reason", "快速会话 Runtime 模型桥接未配置"));
            }

            @Override
            public void cleanup(
                    AuthenticatedUser actor, ConversationSessionWorkspace workspace,
                    String runtimeSessionId) {
                // 失败发生在 Runtime 创建前时没有外部资源需要清理。
            }
        };
    }
}
