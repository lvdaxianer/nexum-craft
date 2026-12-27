package com.nexumcraft.platform.auth.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.concurrent.Callable;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.when;

/**
 * 验证 Bearer 会话可以建立统一 SecurityContext，并保护 API 路径。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(BearerSecurityIntegrationTest.ProbeController.class)
class BearerSecurityIntegrationTest {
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
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    /**
     * 准备一个没有特殊权限的启用用户。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @BeforeEach
    void prepareUser() {
        when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "member", passwordEncoder.encode(PASSWORD), "普通成员", null,
                UserStatus.ENABLED));
    }

    /**
     * 验证缺少或伪造 Bearer 凭证时无法访问受保护接口。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectMissingAndInvalidBearerToken() throws Exception {
        mockMvc.perform(get("/api/v1/security-probe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/audit/token-usage"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        mockMvc.perform(get("/api/v1/security-probe")
                        .header("Authorization", "Bearer forged-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("SESSION_INVALID"));
    }

    /**
     * 验证有效 Bearer 凭证可以建立认证上下文。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldPopulateSecurityContextForValidBearerToken() throws Exception {
        String token = login();

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.username").value("member"));
    }

    @Test
    void shouldRejectTokenUsageWithoutMenuPermission() throws Exception {
        String token = login();

        mockMvc.perform(get("/api/v1/audit/token-usage")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 验证已认证用户访问未注册的受保护 API 仍然默认拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldRejectUnknownProtectedApiForAuthenticatedUser() throws Exception {
        String token = login();

        mockMvc.perform(get("/api/v1/not-registered")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));
    }

    /**
     * 验证异步续发不会因为无状态 Bearer 上下文已清理而重新触发授权拒绝。
     *
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @Test
    void shouldAllowAuthenticatedAsyncContinuation() throws Exception {
        String token = login();

        var initial = mockMvc.perform(get("/api/v1/security-probe-async")
                        .header("Authorization", "Bearer " + token))
                .andExpect(request().asyncStarted())
                .andReturn();

        mockMvc.perform(asyncDispatch(initial))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("async"));
    }

    /**
     * 执行登录并返回访问凭证。
     *
     * @return 访问凭证
     * @throws Exception MockMvc 执行失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private String login() throws Exception {
        String captchaBody = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String captchaId = objectMapper.readTree(captchaBody).path("data").path("captchaId").asText();
        String body = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PasswordEncryptionTestSupport.loginJson(
                                passwordEncryptionService.publicKey(), "member", PASSWORD, captchaId)))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        JsonNode response = objectMapper.readTree(body);
        return response.path("data").path("accessToken").asText();
    }

    /**
     * 为测试提供一个必须经过 SecurityContext 的探针接口。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    /**
     * 为测试提供一个必须经过 SecurityContext 的探针控制器。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @RestController
    static class ProbeController {
        /**
         * 读取 SecurityContext 中的认证主体。
         *
         * @return 认证主体结果
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        @GetMapping("/api/v1/security-probe")
        public ProbeResponse probe() {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            return new ProbeResponse(authentication.getName());
        }

        @GetMapping("/api/v1/security-probe-async")
        public Callable<ProbeResponse> probeAsync() {
            return () -> new ProbeResponse("async");
        }
    }

    /**
     * 探针接口响应。
     *
     * @param username 认证用户名
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    record ProbeResponse(String username) {
    }
}
