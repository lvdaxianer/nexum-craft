package com.nexumcraft.platform.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 验证 traceId 过滤器的上下文注入和清理边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class TraceIdFilterTest {
    private static final String TRACE_HEADER = "X-Trace-Id";
    private static final String VALID_TRACE_ID = "trace-20261202";

    /**
     * 验证过滤器向响应传播 traceId，并在请求结束后清理 MDC。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws ServletException 当过滤器链失败时抛出
     * @throws IOException 当过滤器链失败时抛出
     */
    @Test
    void shouldPropagateAndClearTraceContext() throws ServletException, IOException {
        TraceIdFilter filter = new TraceIdFilter();
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        request.addHeader(TRACE_HEADER, VALID_TRACE_ID);

        filter.doFilter(request, response, (servletRequest, servletResponse) ->
                assertThat(MDC.get(TraceContext.TRACE_ID_KEY)).isEqualTo(VALID_TRACE_ID));

        assertThat(response.getHeader(TRACE_HEADER)).isEqualTo(VALID_TRACE_ID);
        assertThat(MDC.get(TraceContext.TRACE_ID_KEY)).isNull();
    }
}
