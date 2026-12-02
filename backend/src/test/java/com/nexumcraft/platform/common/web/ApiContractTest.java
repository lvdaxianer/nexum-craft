package com.nexumcraft.platform.common.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;

/**
 * 验证公共 API 错误契约和请求 traceId 隔离。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
class ApiContractTest {
    private static final String TRACE_HEADER = "X-Trace-Id";
    private static final String VALID_TRACE_ID = "trace-20261202";
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 验证参数校验错误包含稳定错误码、中文提示和上游 traceId。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    @Test
    void shouldReturnStableValidationErrorWithTraceId() throws Exception {
        JsonNode body = performInvalidRequest(VALID_TRACE_ID);

        assertThat(body.path("errorCode").asText()).isEqualTo("VALIDATION_ERROR");
        assertThat(body.path("message").asText()).isEqualTo("参数校验失败");
        assertThat(body.path("traceId").asText()).isEqualTo(VALID_TRACE_ID);
        assertThat(body.path("details").path("name").asText()).isNotBlank();
    }

    /**
     * 验证不合法或缺失的 traceId 不会泄漏上一请求的上下文。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    @Test
    void shouldReplaceInvalidTraceIdAndIsolateRequests() throws Exception {
        performInvalidRequest(VALID_TRACE_ID);
        JsonNode body = performInvalidRequest(null);

        assertThat(body.path("traceId").asText()).isNotBlank();
        assertThat(body.path("traceId").asText()).isNotEqualTo(VALID_TRACE_ID);
    }

    /**
     * 验证不支持的媒体类型使用稳定错误码。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    @Test
    void shouldRejectUnsupportedContentTypeSafely() throws Exception {
        MockMvc mockMvc = createMockMvc();

        mockMvc.perform(post("/contract-probe")
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("name"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .contains("UNSUPPORTED_MEDIA_TYPE"));
    }

    /**
     * 验证未预期异常不会把内部异常文本返回给调用方。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    @Test
    void shouldSanitizeUnexpectedFailure() throws Exception {
        MockMvc mockMvc = createMockMvc();

        mockMvc.perform(post("/contract-probe/failure"))
                .andExpect(status().isInternalServerError())
                .andExpect(result -> {
                    String body = result.getResponse().getContentAsString();
                    assertThat(body).contains("INTERNAL_ERROR");
                    assertThat(body).doesNotContain("internal-secret");
                });
    }

    /**
     * 发起一个故意失败的契约探针请求。
     *
     * @param traceId 请求携带的 traceId
     * @return 错误响应 JSON
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     * @throws Exception 当 MockMvc 请求失败时抛出
     */
    private JsonNode performInvalidRequest(String traceId) throws Exception {
        MockMvc mockMvc = createMockMvc();
        var requestBuilder = post("/contract-probe")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}");
        if (traceId != null) {
            requestBuilder.header(TRACE_HEADER, traceId);
        }
        MvcResult result = mockMvc.perform(requestBuilder)
                .andExpect(status().isBadRequest())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    /**
     * 创建包含公共过滤器与异常处理器的独立 MockMvc。
     *
     * @return MockMvc 实例
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private MockMvc createMockMvc() {
        return MockMvcBuilders.standaloneSetup(new ContractProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .addFilters(new TraceIdFilter())
                .build();
    }

    /**
     * 用于隔离验证公共 HTTP 契约的测试控制器。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Controller
    @RequestMapping("/contract-probe")
    static class ContractProbeController {
        /**
         * 接收一个必须包含名称的请求。
         *
         * @param request 请求体
         * @return 空响应
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        @PostMapping
        @ResponseBody
        String create(@Valid @RequestBody ContractRequest request) {
            return request.name();
        }

        /**
         * 构造一个只用于验证兜底异常处理的内部失败。
         *
         * @return 不会正常返回
         * @author lvdaxianer@yeah.net
         * @date 2026-12-02
         */
        @PostMapping("/failure")
        @ResponseBody
        String failure() {
            throw new IllegalStateException("token=internal-secret");
        }
    }

    /**
     * 公共契约测试请求。
     *
     * @param name 名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    record ContractRequest(@NotBlank String name) {
    }
}
