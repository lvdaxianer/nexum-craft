package com.nexumcraft.platform.auth.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.mockito.Mockito.when;

/**
 * 验证管理员预置用户的登录、当前身份和可撤销会话 HTTP 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthEndpointTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    /**
     * 清理会话和用户，保证每个场景使用独立数据。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void cleanUsersAndSessions() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.saveAndFlush(newUser(UserStatus.ENABLED));
    }

    /**
     * 验证有效用户可以登录、读取当前身份并退出使会话失效。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldLoginReadIdentityAndRevokeSession() throws Exception {
        MvcResult login = login(PASSWORD);
        String token = jsonValue(login, "accessToken");
        String tokenHash = jdbcTemplate.queryForObject(
                "select token_hash from user_sessions", String.class);
        String refreshTokenHash = jdbcTemplate.queryForObject(
                "select refresh_token_hash from user_sessions", String.class);
        org.assertj.core.api.Assertions.assertThat(tokenHash)
                .hasSize(64)
                .isNotEqualTo(token);
        org.assertj.core.api.Assertions.assertThat(refreshTokenHash).hasSize(64);

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("admin"));

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
    }

    /**
     * 未勾选记住我时只创建浏览器会话 Cookie，并保存短期刷新策略。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldCreateSessionCookieWhenRememberMeIsDisabled() throws Exception {
        MvcResult login = login(PASSWORD, false);

        org.assertj.core.api.Assertions.assertThat(login.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .doesNotContain("Max-Age=");
        org.assertj.core.api.Assertions.assertThat(sessionRepository.findAll().getFirst().isRememberMe())
                .isFalse();
    }

    /**
     * 勾选记住我时创建七天持久化 Cookie，并保存记住我策略。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-03
     */
    @Test
    void shouldCreatePersistentCookieWhenRememberMeIsEnabled() throws Exception {
        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(PASSWORD, true)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString("Max-Age=604800")))
                .andReturn();
        org.assertj.core.api.Assertions.assertThat(login.getResponse().getHeader(HttpHeaders.SET_COOKIE))
                .contains("Max-Age=604800");
        org.assertj.core.api.Assertions.assertThat(sessionRepository.findAll().getFirst().isRememberMe())
                .isTrue();
    }

    /**
     * 验证错误凭据不泄露用户是否存在。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectInvalidCredentialsWithStableError() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody("wrong-password")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("AUTHENTICATION_FAILED"));
        org.assertj.core.api.Assertions.assertThat(sessionRepository.count()).isZero();
    }

    /**
     * 验证登录必须提供验证码。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRequireCaptchaForLogin() throws Exception {
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\""
                                + PASSWORD + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    /**
     * 验证没有 Bearer 凭证时不能读取当前身份。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectMissingCredential() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
    }

    /**
     * 验证禁用用户即使密码正确也不能登录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectDisabledUser() throws Exception {
        sessionRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.saveAndFlush(newUser(UserStatus.DISABLED));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("ACCOUNT_DISABLED"));
    }

    /**
     * 验证已经过期的会话不能读取当前身份。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectExpiredSession() throws Exception {
        String token = jsonValue(login(PASSWORD), "accessToken");
        jdbcTemplate.update(
                "update user_sessions set expires_at = ?",
                java.time.Instant.now().minusSeconds(1));

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
    }

    /**
     * 执行登录请求。
     *
     * @param password 登录密码
     * @return 登录响应
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private MvcResult login(String password) throws Exception {
        return login(password, false);
    }

    private MvcResult login(String password, boolean rememberMe) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody(password, rememberMe)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, allOf(
                        containsString("NEXUM_REFRESH_TOKEN="),
                        containsString("HttpOnly"),
                        containsString("Path=/api/v1/auth"),
                        containsString("SameSite=Lax"))))
                .andExpect(jsonPath("$.user.username").value("admin"))
                .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andReturn();
    }

    /**
     * 创建测试用户。
     *
     * @param status 用户状态
     * @return 测试用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private PlatformUser newUser(UserStatus status) {
        return new PlatformUser(
                PLATFORM_ID, "admin", passwordEncoder.encode(PASSWORD), "平台管理员", null, status);
    }

    /**
     * 构造登录请求 JSON。
     *
     * @param password 登录密码
     * @return JSON 字符串
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String loginBody(String password) {
        return loginBody(password, false);
    }

    private String loginBody(String password, boolean rememberMe) {
        try {
            String response = mockMvc.perform(get("/api/v1/auth/captcha"))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            JsonNode captcha = new ObjectMapper().readTree(response);
            return "{\"username\":\"admin\",\"password\":\"" + password
                    + "\",\"captchaId\":\"" + captcha.get("captchaId").asText()
                    + "\",\"captchaCode\":\"ABCD\",\"rememberMe\":" + rememberMe + "}";
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to create test captcha", exception);
        }
    }

    /**
     * 从登录响应中读取访问凭证。
     *
     * @param result 登录响应
     * @return 访问凭证
     * @throws Exception 响应读取失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String jsonValue(MvcResult result, String field) throws Exception {
        String body = result.getResponse().getContentAsString();
        int start = body.indexOf('"' + field + '"');
        int valueStart = body.indexOf('"', start + field.length() + 2) + 1;
        int valueEnd = body.indexOf('"', valueStart);
        return body.substring(valueStart, valueEnd);
    }

    /**
     * 构造 Bearer 认证头。
     *
     * @param token 访问凭证
     * @return 认证头值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String bearer(String token) {
        return "Bearer " + token;
    }
}
