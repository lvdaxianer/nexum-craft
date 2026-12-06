package com.nexumcraft.platform.common.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/**
 * 验证统一成功响应的 JSON 契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class ApiResponseTest {
    private static final String SUCCESS_CODE = "OK";
    private static final String SUCCESS_MESSAGE = "操作成功";
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 验证对象数据位于统一响应的 data 字段中。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     * @throws Exception 当响应序列化失败时抛出
     */
    @Test
    void wrapsObjectDataWithStableSuccessFields() throws Exception {
        JsonNode body = objectMapper.readTree(objectMapper.writeValueAsString(
                ApiResponse.success(Map.of("id", "user-1"))));

        assertThat(body.path("code").asText()).isEqualTo(SUCCESS_CODE);
        assertThat(body.path("message").asText()).isEqualTo(SUCCESS_MESSAGE);
        assertThat(body.path("data").path("id").asText()).isEqualTo("user-1");
    }

    /**
     * 验证列表和分页数据均保持在 data 字段中。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     * @throws Exception 当响应序列化失败时抛出
     */
    @Test
    void wrapsListAndPageDataWithoutChangingBusinessFields() throws Exception {
        ApiResponse<List<String>> listResponse = ApiResponse.success(List.of("one"));
        ApiResponse<PageResponse<String>> pageResponse = ApiResponse.success(
                PageResponse.of(List.of("one"), 1, 20, 1));

        JsonNode listBody = objectMapper.readTree(objectMapper.writeValueAsString(listResponse));
        JsonNode pageBody = objectMapper.readTree(objectMapper.writeValueAsString(pageResponse));

        assertThat(listBody.path("data").isArray()).isTrue();
        assertThat(listBody.path("data").get(0).asText()).isEqualTo("one");
        assertThat(pageBody.path("data").path("items").get(0).asText()).isEqualTo("one");
        assertThat(pageBody.path("data").path("total").asInt()).isEqualTo(1);
    }

    /**
     * 验证没有业务数据时仍返回统一字段，而不是返回裸 null。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     * @throws Exception 当响应序列化失败时抛出
     */
    @Test
    void keepsNullDataInsideSuccessEnvelope() throws Exception {
        JsonNode body = objectMapper.readTree(objectMapper.writeValueAsString(ApiResponse.success(null)));

        assertThat(body.path("code").asText()).isEqualTo(SUCCESS_CODE);
        assertThat(body.path("message").asText()).isEqualTo(SUCCESS_MESSAGE);
        assertThat(body.has("data")).isTrue();
        assertThat(body.path("data").isNull()).isTrue();
    }

}
