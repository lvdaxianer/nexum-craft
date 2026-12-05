package com.nexumcraft.platform.session.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 通过服务端受控 HTTP 边界访问 Nexum-AI beta4 Runtime。 */
@Service
public class HttpNexumSessionGateway implements NexumSessionGateway {
    private static final Logger LOG = LoggerFactory.getLogger(HttpNexumSessionGateway.class);
    private static final String SESSION_CREATE_PATH = "/api/experimental/nexum/session";
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;

    public HttpNexumSessionGateway(
            ObjectMapper objectMapper,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    @Override
    public NexumSessionResult getOrCreate(NexumSessionRequest request) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session create started target={}", runtimeUrl);
        try {
            HttpResponse<byte[]> response = httpClient.send(
                    buildRequest(request), HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warn("Nexum session create failed status={} durationMs={}",
                        response.statusCode(), elapsedMs(startedAt));
                throw unavailable("Runtime 返回 HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            String sessionId = root.path("data").path("id").asText("").trim();
            if (sessionId.isEmpty()) {
                throw unavailable("Runtime 返回的会话缺少 id");
            }
            LOG.debug("Nexum session create completed durationMs={}", elapsedMs(startedAt));
            return new NexumSessionResult(sessionId, 0L);
        } catch (IOException exception) {
            LOG.warn("Nexum session create failed durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 连接失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session create interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        }
    }

    private HttpRequest buildRequest(NexumSessionRequest request) throws IOException {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("directory", request.workspaceDirectory().toString());
        body.put("name", request.scenario().value().equals("qa") ? "长期问答会话" : "需求交付会话");
        body.put("mode", "build");
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(runtimeUrl + SESSION_CREATE_PATH))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body)));
        if (!runtimeToken.isEmpty()) {
            builder.header("Authorization", "Bearer " + runtimeToken);
        }
        return builder.build();
    }

    private ProjectException unavailable(String reason) {
        return new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                Map.of("reason", reason));
    }

    private long elapsedMs(long startedAt) {
        return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
    }

    private String trimTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }
}
