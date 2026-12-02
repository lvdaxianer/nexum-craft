package com.nexumcraft.platform.common.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 当前私有化部署的平台标识配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@ConfigurationProperties(prefix = "nexum")
public class PlatformProperties {
    private String platformId;

    /**
     * 返回平台标识。
     *
     * @return 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getPlatformId() {
        return platformId;
    }

    /**
     * 设置平台标识。
     *
     * @param platformId 平台标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setPlatformId(String platformId) {
        this.platformId = platformId;
    }
}
