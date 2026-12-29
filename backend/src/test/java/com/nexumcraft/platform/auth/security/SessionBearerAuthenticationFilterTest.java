package com.nexumcraft.platform.auth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.nexumcraft.platform.auth.service.AuthService;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.common.config.PlatformProperties;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/** 验证用户会话过滤器不会拦截由内部服务自行认证的 Runtime 回调。 */
class SessionBearerAuthenticationFilterTest {
    @Test
    void skipsNexumInternalCallbacksThatValidateTheirOwnServiceToken() throws Exception {
        TestableFilter filter = filter();

        assertThat(filter.shouldSkip(request("/api/internal/nexum/article-shares"))).isTrue();
        assertThat(filter.shouldSkip(request("/api/internal/nexum/token-usage"))).isTrue();
    }

    @Test
    void passesInternalCallbackToItsControllerEvenWhenAuthorizationLooksLikeUserBearer() throws Exception {
        TestableFilter filter = filter();
        MockHttpServletRequest request = request("/api/internal/nexum/article-shares");
        request.addHeader("Authorization", "Bearer runtime-service-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isSameAs(request);
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }

    @Test
    void stillProcessesUserBearerRequests() throws Exception {
        TestableFilter filter = filter();

        assertThat(filter.shouldSkip(request("/api/v1/sessions/session-1/article-shares"))).isFalse();
    }

    private TestableFilter filter() {
        return new TestableFilter(
                mock(AuthService.class), new PlatformProperties(),
                mock(SecurityErrorResponseWriter.class), mock(AuditLogWriter.class));
    }

    private MockHttpServletRequest request(String path) {
        return new MockHttpServletRequest("POST", path);
    }

    private static final class TestableFilter extends SessionBearerAuthenticationFilter {
        private TestableFilter(
                AuthService authService, PlatformProperties platformProperties,
                SecurityErrorResponseWriter responseWriter, AuditLogWriter auditLogWriter) {
            super(authService, platformProperties, responseWriter, auditLogWriter);
        }

        private boolean shouldSkip(HttpServletRequest request) throws ServletException {
            return shouldNotFilter(request);
        }
    }
}
