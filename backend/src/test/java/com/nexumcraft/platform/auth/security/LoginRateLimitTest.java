package com.nexumcraft.platform.auth.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.when;

/**
 * 验证登录失败次数在有界窗口内受到限制。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {
    "nexum.auth.login-max-attempts=2",
    "nexum.auth.login-window=PT10M"
})
class LoginRateLimitTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    /**
     * 准备登录用户并清空旧会话。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void prepareUser() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        auditLogRepository.deleteAll();
        sessionRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.saveAndFlush(new PlatformUser(
                "test-platform", "admin", passwordEncoder.encode("correct-password"),
                "平台管理员", null, UserStatus.ENABLED));
    }

    /**
     * 验证超过失败上限后返回稳定限流错误。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldLimitRepeatedFailedLogins() throws Exception {
        login("wrong-password").andExpect(status().isUnauthorized());
        login("correct-password")
                .andExpect(status().isOk());
        login("wrong-password").andExpect(status().isUnauthorized());
        login("wrong-password").andExpect(status().isUnauthorized());
        login("wrong-password")
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.errorCode").value("RATE_LIMITED"));

        org.assertj.core.api.Assertions.assertThat(auditLogRepository
                        .findByPlatformIdOrderByCreatedAtDescIdDesc("test-platform"))
                .anySatisfy(entry -> {
                    org.assertj.core.api.Assertions.assertThat(entry.getAuditType())
                            .isEqualTo(AuditType.LOGIN);
                    org.assertj.core.api.Assertions.assertThat(entry.getAction())
                            .isEqualTo("LOGIN");
                    org.assertj.core.api.Assertions.assertThat(entry.getResult())
                            .isEqualTo("FAILED");
                    org.assertj.core.api.Assertions.assertThat(entry.getDetails())
                            .contains("RATE_LIMITED");
                });
    }

    /**
     * 执行登录请求。
     *
     * @param password 登录密码
     * @return MockMvc 结果动作
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private org.springframework.test.web.servlet.ResultActions login(String password) throws Exception {
        String captchaBody = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String captchaId = objectMapper.readTree(captchaBody).path("data").path("captchaId").asText();
        return mockMvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(PasswordEncryptionTestSupport.loginJson(
                        passwordEncryptionService.publicKey(), "admin", password, captchaId)));
    }
}
