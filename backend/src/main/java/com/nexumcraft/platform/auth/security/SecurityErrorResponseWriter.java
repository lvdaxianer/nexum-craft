package com.nexumcraft.platform.auth.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.ApiErrorResponse;
import com.nexumcraft.platform.common.web.TraceContext;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * 将安全过滤链异常写成平台统一错误响应。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@Component
public class SecurityErrorResponseWriter {
    private final ObjectMapper objectMapper;

    /**
     * 创建安全错误响应写入器。
     *
     * @param objectMapper JSON 序列化器
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public SecurityErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    /**
     * 写出不包含框架异常细节的统一错误响应。
     *
     * @param response HTTP 响应
     * @param errorCode 稳定错误码
     * @throws IOException 响应写入失败
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public void write(HttpServletResponse response, ApiErrorCode errorCode) throws IOException {
        if (response.isCommitted()) {
            return;
        }
        String traceId = TraceContext.current().orElseGet(() -> TraceContext.resolve(null));
        response.setStatus(errorCode.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), ApiErrorResponse.of(errorCode, traceId));
    }
}
