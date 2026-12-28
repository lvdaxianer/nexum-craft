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
    private String rootDirectory;
    private String publicBaseUrl;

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

    /**
     * 返回平台资源根目录。
     *
     * @return 平台资源根目录
     */
    public String getRootDirectory() {
        return rootDirectory;
    }

    /**
     * 设置平台资源根目录。
     *
     * @param rootDirectory 平台资源根目录
     */
    public void setRootDirectory(String rootDirectory) {
        this.rootDirectory = rootDirectory;
    }

    /** 返回公开预览页面基础地址。 */
    public String getPublicBaseUrl() { return publicBaseUrl; }

    /** 设置公开预览页面基础地址。 */
    public void setPublicBaseUrl(String publicBaseUrl) { this.publicBaseUrl = publicBaseUrl; }
}
