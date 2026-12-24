package com.nexumcraft.platform.auth.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 认证会话和首个管理员的配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@ConfigurationProperties(prefix = "nexum.auth")
public class AuthProperties {
    private Duration sessionTtl = Duration.ofHours(8);
    private Duration accessTokenTtl = Duration.ofMinutes(15);
    private Duration refreshTokenTtl = Duration.ofDays(7);
    private Duration sessionRefreshTokenTtl = Duration.ofHours(12);
    private String refreshCookieName = "NEXUM_REFRESH_TOKEN";
    private String refreshCookiePath = "/api/v1/auth";
    private boolean refreshCookieSecure;
    private String refreshCookieSameSite = "Lax";
    private Duration captchaTtl = Duration.ofMinutes(2);
    private int captchaMaxAttempts = 5;
    private Duration captchaCleanupInterval = Duration.ofMinutes(10);
    private Duration loginWindow = Duration.ofMinutes(1);
    private int loginMaxAttempts = 10;
    private String passwordEncryptionPrivateKey = "";
    private String passwordEncryptionKeyId = "local-dev";
    private Duration passwordEncryptionClockSkew = Duration.ofMinutes(5);
    private Duration passwordEncryptionCleanupInterval = Duration.ofMinutes(10);
    private AdminProperties admin = new AdminProperties();

    /**
     * 返回密码加密私钥配置。
     *
     * @return base64 或 PEM PKCS#8 私钥
     */
    public String getPasswordEncryptionPrivateKey() {
        return passwordEncryptionPrivateKey;
    }

    /**
     * 设置密码加密私钥配置。
     *
     * @param passwordEncryptionPrivateKey base64 或 PEM PKCS#8 私钥
     */
    public void setPasswordEncryptionPrivateKey(String passwordEncryptionPrivateKey) {
        this.passwordEncryptionPrivateKey = passwordEncryptionPrivateKey;
    }

    /**
     * 返回密码加密公钥版本标识。
     *
     * @return 公钥版本标识
     */
    public String getPasswordEncryptionKeyId() {
        return passwordEncryptionKeyId;
    }

    /**
     * 设置密码加密公钥版本标识。
     *
     * @param passwordEncryptionKeyId 公钥版本标识
     */
    public void setPasswordEncryptionKeyId(String passwordEncryptionKeyId) {
        this.passwordEncryptionKeyId = passwordEncryptionKeyId;
    }

    /**
     * 返回密码加密时间窗口。
     *
     * @return 时间窗口
     */
    public Duration getPasswordEncryptionClockSkew() {
        return passwordEncryptionClockSkew;
    }

    /**
     * 设置密码加密时间窗口。
     *
     * @param passwordEncryptionClockSkew 时间窗口
     */
    public void setPasswordEncryptionClockSkew(Duration passwordEncryptionClockSkew) {
        this.passwordEncryptionClockSkew = passwordEncryptionClockSkew;
    }

    /**
     * 返回密码加密 nonce 清理间隔。
     *
     * @return 清理间隔
     */
    public Duration getPasswordEncryptionCleanupInterval() {
        return passwordEncryptionCleanupInterval;
    }

    /**
     * 设置密码加密 nonce 清理间隔。
     *
     * @param passwordEncryptionCleanupInterval 清理间隔
     */
    public void setPasswordEncryptionCleanupInterval(Duration passwordEncryptionCleanupInterval) {
        this.passwordEncryptionCleanupInterval = passwordEncryptionCleanupInterval;
    }

    /**
     * 返回会话有效期。
     *
     * @return 会话有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getSessionTtl() {
        return sessionTtl;
    }

    /**
     * 设置会话有效期。
     *
     * @param sessionTtl 会话有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setSessionTtl(Duration sessionTtl) {
        this.sessionTtl = sessionTtl;
    }

    /**
     * 返回访问令牌有效期。
     *
     * @return 访问令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getAccessTokenTtl() {
        return accessTokenTtl;
    }

    /**
     * 设置访问令牌有效期。
     *
     * @param accessTokenTtl 访问令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setAccessTokenTtl(Duration accessTokenTtl) {
        this.accessTokenTtl = accessTokenTtl;
    }

    /**
     * 返回刷新令牌有效期。
     *
     * @return 刷新令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getRefreshTokenTtl() {
        return refreshTokenTtl;
    }

    /**
     * 设置刷新令牌有效期。
     *
     * @param refreshTokenTtl 刷新令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRefreshTokenTtl(Duration refreshTokenTtl) {
        this.refreshTokenTtl = refreshTokenTtl;
    }

    /**
     * 返回未勾选记住我时的刷新令牌有效期。
     *
     * @return 浏览器会话刷新令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    public Duration getSessionRefreshTokenTtl() {
        return sessionRefreshTokenTtl;
    }

    /**
     * 设置未勾选记住我时的刷新令牌有效期。
     *
     * @param sessionRefreshTokenTtl 浏览器会话刷新令牌有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    public void setSessionRefreshTokenTtl(Duration sessionRefreshTokenTtl) {
        this.sessionRefreshTokenTtl = sessionRefreshTokenTtl;
    }

    /**
     * 返回刷新令牌 Cookie 名称。
     *
     * @return Cookie 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getRefreshCookieName() {
        return refreshCookieName;
    }

    /**
     * 设置刷新令牌 Cookie 名称。
     *
     * @param refreshCookieName Cookie 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRefreshCookieName(String refreshCookieName) {
        this.refreshCookieName = refreshCookieName;
    }

    /**
     * 返回刷新令牌 Cookie 路径。
     *
     * @return Cookie 路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getRefreshCookiePath() {
        return refreshCookiePath;
    }

    /**
     * 设置刷新令牌 Cookie 路径。
     *
     * @param refreshCookiePath Cookie 路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRefreshCookiePath(String refreshCookiePath) {
        this.refreshCookiePath = refreshCookiePath;
    }

    /**
     * 返回刷新令牌 Cookie 是否启用 Secure。
     *
     * @return 是否启用 Secure
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public boolean isRefreshCookieSecure() {
        return refreshCookieSecure;
    }

    /**
     * 设置刷新令牌 Cookie 是否启用 Secure。
     *
     * @param refreshCookieSecure 是否启用 Secure
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRefreshCookieSecure(boolean refreshCookieSecure) {
        this.refreshCookieSecure = refreshCookieSecure;
    }

    /**
     * 返回刷新令牌 Cookie SameSite 属性。
     *
     * @return SameSite 属性
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public String getRefreshCookieSameSite() {
        return refreshCookieSameSite;
    }

    /**
     * 设置刷新令牌 Cookie SameSite 属性。
     *
     * @param refreshCookieSameSite SameSite 属性
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setRefreshCookieSameSite(String refreshCookieSameSite) {
        this.refreshCookieSameSite = refreshCookieSameSite;
    }

    /**
     * 返回验证码有效期。
     *
     * @return 验证码有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getCaptchaTtl() {
        return captchaTtl;
    }

    /**
     * 设置验证码有效期。
     *
     * @param captchaTtl 验证码有效期
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setCaptchaTtl(Duration captchaTtl) {
        this.captchaTtl = captchaTtl;
    }

    /**
     * 返回验证码最大失败次数。
     *
     * @return 最大失败次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public int getCaptchaMaxAttempts() {
        return captchaMaxAttempts;
    }

    /**
     * 设置验证码最大失败次数。
     *
     * @param captchaMaxAttempts 最大失败次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setCaptchaMaxAttempts(int captchaMaxAttempts) {
        this.captchaMaxAttempts = captchaMaxAttempts;
    }

    /**
     * 返回验证码清理间隔。
     *
     * @return 清理间隔
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getCaptchaCleanupInterval() {
        return captchaCleanupInterval;
    }

    /**
     * 设置验证码清理间隔。
     *
     * @param captchaCleanupInterval 清理间隔
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setCaptchaCleanupInterval(Duration captchaCleanupInterval) {
        this.captchaCleanupInterval = captchaCleanupInterval;
    }

    /**
     * 返回登录限流窗口。
     *
     * @return 登录限流窗口
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public Duration getLoginWindow() {
        return loginWindow;
    }

    /**
     * 设置登录限流窗口。
     *
     * @param loginWindow 登录限流窗口
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setLoginWindow(Duration loginWindow) {
        this.loginWindow = loginWindow;
    }

    /**
     * 返回登录最大尝试次数。
     *
     * @return 最大尝试次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public int getLoginMaxAttempts() {
        return loginMaxAttempts;
    }

    /**
     * 设置登录最大尝试次数。
     *
     * @param loginMaxAttempts 最大尝试次数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setLoginMaxAttempts(int loginMaxAttempts) {
        this.loginMaxAttempts = loginMaxAttempts;
    }

    /**
     * 返回首个管理员配置。
     *
     * @return 首个管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public AdminProperties getAdmin() {
        return admin;
    }

    /**
     * 设置首个管理员配置。
     *
     * @param admin 首个管理员配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void setAdmin(AdminProperties admin) {
        this.admin = admin;
    }

    /**
     * 首个管理员配置，密码只用于启动时摘要化，不参与日志输出。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static class AdminProperties {
        private String username = "";
        private String password = "";
        private String displayName = "";
        private boolean syncPassword;
        private boolean required;

        /**
         * 返回管理员用户名。
         *
         * @return 管理员用户名
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public String getUsername() {
            return username;
        }

        /**
         * 设置管理员用户名。
         *
         * @param username 管理员用户名
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public void setUsername(String username) {
            this.username = username;
        }

        /**
         * 返回管理员初始密码。
         *
         * @return 管理员初始密码
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public String getPassword() {
            return password;
        }

        /**
         * 设置管理员初始密码。
         *
         * @param password 管理员初始密码
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public void setPassword(String password) {
            this.password = password;
        }

        /**
         * 返回管理员展示名称。
         *
         * @return 管理员展示名称
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public String getDisplayName() {
            return displayName;
        }

        /**
         * 设置管理员展示名称。
         *
         * @param displayName 管理员展示名称
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        /**
         * 返回是否在启动时同步既有管理员密码。
         *
         * @return 是否同步既有管理员密码
         * @author lvdaxianer@yeah.net
         * @date 2026-12-06
         */
        public boolean isSyncPassword() {
            return syncPassword;
        }

        /**
         * 设置是否在启动时同步既有管理员密码。
         *
         * @param syncPassword 是否同步既有管理员密码
         * @author lvdaxianer@yeah.net
         * @date 2026-12-06
         */
        public void setSyncPassword(boolean syncPassword) {
            this.syncPassword = syncPassword;
        }

        /**
         * 返回是否要求启动时完成管理员预置。
         *
         * @return 是否要求管理员配置完整
         * @author lvdaxianer@yeah.net
         * @date 2026-12-24
         */
        public boolean isRequired() {
            return required;
        }

        /**
         * 设置是否要求启动时完成管理员预置。
         *
         * @param required 是否要求管理员配置完整
         * @author lvdaxianer@yeah.net
         * @date 2026-12-24
         */
        public void setRequired(boolean required) {
            this.required = required;
        }
    }

}
