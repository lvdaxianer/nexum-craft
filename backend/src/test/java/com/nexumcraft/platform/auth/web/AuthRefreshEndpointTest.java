package com.nexumcraft.platform.auth.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserSession;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.RefreshTokenRecordRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import static org.mockito.Mockito.when;

/**
 * 验证 Refresh Token 轮换、重放撤销和退出清理契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthRefreshEndpointTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private RefreshTokenRecordRepository refreshTokenRecordRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    @BeforeEach
    void prepareUser() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        auditLogRepository.deleteAll();
        refreshTokenRecordRepository.deleteAll();
        sessionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "admin", passwordEncoder.encode(PASSWORD), "平台管理员", null,
                UserStatus.ENABLED));
    }

    @Test
    void shouldRotateRefreshTokenAndRevokeSessionOnReplay() throws Exception {
        MvcResult login = login();
        String firstAccessToken = accessToken(login);
        Cookie firstRefreshCookie = refreshCookie(login);

        MvcResult refresh = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(firstRefreshCookie))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.user.permissionCodes").isArray())
                .andExpect(jsonPath("$.data.user.permissionCodes").isEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        not(containsString("Max-Age="))))
                .andReturn();
        String nextAccessToken = accessToken(refresh);
        Cookie nextRefreshCookie = refreshCookie(refresh);

        org.assertj.core.api.Assertions.assertThat(nextAccessToken)
                .isNotEqualTo(firstAccessToken);
        org.assertj.core.api.Assertions.assertThat(nextRefreshCookie.getValue())
                .isNotEqualTo(firstRefreshCookie.getValue());
        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(nextAccessToken)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(firstRefreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(nextRefreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));

        UserSession session = sessionRepository.findAll().getFirst();
        org.assertj.core.api.Assertions.assertThat(session.getRevokeReason())
                .isEqualTo("REFRESH_TOKEN_REPLAY");
    }

    @Test
    void shouldPreservePersistentCookieWhenRememberMeIsEnabled() throws Exception {
        MvcResult login = login(true);

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie(login)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString("Max-Age=604800")));
    }

    @Test
    void shouldLogoutAndClearBothCredentials() throws Exception {
        MvcResult login = login();
        String accessToken = accessToken(login);
        Cookie refreshCookie = refreshCookie(login);

        mockMvc.perform(post("/api/v1/auth/logout")
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE,
                        containsString("Max-Age=0")));

        mockMvc.perform(get("/api/v1/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, bearer(accessToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
        UserSession session = sessionRepository.findAll().getFirst();
        org.assertj.core.api.Assertions.assertThat(session.getRefreshTokenHash()).isNull();

        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                        .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID))
                .anySatisfy(entry -> {
                    org.assertj.core.api.Assertions.assertThat(entry.getAuditType())
                            .isEqualTo(AuditType.LOGIN);
                    org.assertj.core.api.Assertions.assertThat(entry.getAction())
                            .isEqualTo("LOGOUT");
                    org.assertj.core.api.Assertions.assertThat(entry.getResult())
                            .isEqualTo("SUCCESS");
                });
    }

    /**
     * 验证刷新成功和刷新凭证重放都会生成登录审计记录。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    @Test
    void shouldAuditRefreshSuccessAndReplayFailure() throws Exception {
        MvcResult login = login();
        Cookie refreshCookie = refreshCookie(login);

        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/v1/auth/refresh").cookie(refreshCookie))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));

        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                        .findByPlatformIdOrderByCreatedAtDescIdDesc(PLATFORM_ID))
                .anySatisfy(entry -> {
                    org.assertj.core.api.Assertions.assertThat(entry.getAction())
                            .isEqualTo("SESSION_REFRESHED");
                    org.assertj.core.api.Assertions.assertThat(entry.getResult())
                            .isEqualTo("SUCCESS");
                })
                .anySatisfy(entry -> {
                    org.assertj.core.api.Assertions.assertThat(entry.getAction())
                            .isEqualTo("SESSION_REFRESHED");
                    org.assertj.core.api.Assertions.assertThat(entry.getResult())
                            .isEqualTo("FAILED");
                });
    }

    private MvcResult login() throws Exception {
        return login(false);
    }

    private MvcResult login(boolean rememberMe) throws Exception {
        String captchaBody = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode captcha = objectMapper.readTree(captchaBody);
        return mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PasswordEncryptionTestSupport.loginJson(
                                passwordEncryptionService.publicKey(), "admin", PASSWORD,
                                captcha.path("data").path("captchaId").asText(), rememberMe)))
                .andExpect(status().isOk())
                .andReturn();
    }

    private String accessToken(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asText();
    }

    private Cookie refreshCookie(MvcResult result) {
        return result.getResponse().getCookie("NEXUM_REFRESH_TOKEN");
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
