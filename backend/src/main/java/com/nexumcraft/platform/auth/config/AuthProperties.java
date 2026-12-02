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
    private Duration loginWindow = Duration.ofMinutes(1);
    private int loginMaxAttempts = 10;
    private AdminProperties admin = new AdminProperties();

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
        private String displayName = "平台管理员";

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
    }
}
