package com.nexumcraft.platform.model.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelProbeStatus;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * 验证模型探测会真实访问配置地址并返回后端实测耗时。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
class ModelProbeServiceTest {
    private HttpServer server;

    /**
     * 启动本地兼容服务。
     *
     * @throws Exception 启动失败
     */
    @BeforeEach
    void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1/models/test-model", exchange -> {
            byte[] body = "{\"capabilities\":[\"image-input\"],\"supports_streaming\":true}"
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (exchange) {
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
    }

    /**
     * 关闭本地兼容服务。
     */
    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    /**
     * 成功探测应返回成功状态、能力和非负耗时。
     */
    @Test
    void shouldProbeModelAndReturnMeasuredLatency() {
        ModelCredentialCipher cipher = new ModelCredentialCipher("test-master-key");
        ModelConfiguration model = new ModelConfiguration(
                "test-platform",
                new ModelConfigurationDraft(
                        "Test Model", ModelServiceSource.OPENAI_COMPATIBLE_GATEWAY,
                        "test-model", ModelType.MULTIMODAL, 4096,
                        List.of(ModelCapability.TEXT_INPUT), "", true, false,
                        "http://127.0.0.1:" + server.getAddress().getPort() + "/v1", "api-key"),
                "[\"text-input\"]", cipher.encrypt("api-key"));

        ModelProbeResult result = new ModelProbeService(new ObjectMapper(), cipher).probe(model);

        assertEquals(ModelProbeStatus.SUCCESS, result.status());
        assertTrue(result.modelFound());
        assertTrue(result.latencyMs() >= 0);
        assertEquals(ModelType.MULTIMODAL, result.modelType());
        assertTrue(result.capabilities().contains(ModelCapability.IMAGE_INPUT));
        assertNotNull(result.checkedAt());
    }
}
