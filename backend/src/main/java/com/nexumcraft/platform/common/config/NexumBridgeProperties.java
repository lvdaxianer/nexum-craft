package com.nexumcraft.platform.common.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Backend 与 Nexum Runtime 之间的桥接配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Validated
@ConfigurationProperties(prefix = "nexum.bridge")
public class NexumBridgeProperties {
    @NotBlank(message = "nexum.bridge.token 不能为空")
    private String token;

    /**
     * 返回 Backend 调用 Runtime 使用的服务令牌。
     *
     * @return Runtime bridge 服务令牌
     */
    public String getToken() {
        return token;
    }

    /**
     * 设置 Backend 调用 Runtime 使用的服务令牌。
     *
     * @param token Runtime bridge 服务令牌
     */
    public void setToken(String token) {
        this.token = token;
    }
}
