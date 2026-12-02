package com.nexumcraft.platform.common.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.ServletException;
import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

/**
 * 验证 HTTP 入口审计日志只记录受控摘要。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class RequestAuditFilterTest {
    /**
     * 验证请求入口和出口日志包含方法、路径、状态和耗时信息。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws ServletException 当过滤器链失败时抛出
     * @throws IOException 当过滤器链失败时抛出
     */
    @Test
    void shouldWriteBoundedStartAndCompletionLogs() throws ServletException, IOException {
        Logger logger = (Logger) LoggerFactory.getLogger(RequestAuditFilter.class);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        Level previousLevel = logger.getLevel();
        logger.setLevel(Level.INFO);
        logger.addAppender(appender);
        try {
            MockHttpServletRequest request = new MockHttpServletRequest("GET", "/health");
            MockHttpServletResponse response = new MockHttpServletResponse();
            new TraceIdFilter().doFilter(request, response, (servletRequest, servletResponse) ->
                    new RequestAuditFilter().doFilter(servletRequest, servletResponse,
                            (nestedRequest, nestedResponse) ->
                                    ((MockHttpServletResponse) nestedResponse).setStatus(204)));

            assertThat(appender.list).hasSize(2);
            assertThat(appender.list.get(0).getFormattedMessage()).contains("GET", "/health");
            assertThat(appender.list.get(1).getFormattedMessage())
                    .contains("status=204", "durationMs=");
            assertThat(appender.list).allSatisfy(event ->
                    assertThat(event.getMDCPropertyMap()).containsKey(TraceContext.TRACE_ID_KEY));
            assertThat(MDC.get(TraceContext.TRACE_ID_KEY)).isNull();
        } finally {
            logger.detachAppender(appender);
            logger.setLevel(previousLevel);
        }
    }
}
