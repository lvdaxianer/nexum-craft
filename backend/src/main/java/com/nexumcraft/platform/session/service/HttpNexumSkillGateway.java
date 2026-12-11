package com.nexumcraft.platform.session.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * 通过服务端受控 HTTP 边界管理 Nexum Runtime Skill。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Service
public class HttpNexumSkillGateway implements NexumSkillGateway {
    private static final Logger LOG = LoggerFactory.getLogger(HttpNexumSkillGateway.class);
    private static final String SKILL_REGISTER_PATH = "/api/nexum/skills/register";

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;

    @Autowired
    public HttpNexumSkillGateway(
            ObjectMapper objectMapper,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken);
    }

    private HttpNexumSkillGateway(
            ObjectMapper objectMapper, HttpClient httpClient, String runtimeUrl, String runtimeToken) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    @Override
    public String register(Path skillDirectory) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum skill register started target={}", runtimeUrl);
        ObjectNode body = objectMapper.createObjectNode();
        body.put("address", skillDirectory.toAbsolutePath().normalize().toString());
        try {
            JsonNode root = send("POST", SKILL_REGISTER_PATH, body);
            String skillId = root.path("data").path("id").asText("").trim();
            if (skillId.isEmpty()) throw unavailable("Runtime 注册 Skill 返回的 id 为空");
            LOG.debug("Nexum skill register completed durationMs={}", elapsedMs(startedAt));
            return skillId;
        } catch (IOException exception) {
            LOG.warn("Nexum skill register failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime Skill 注册失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum skill register interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) throw projectException;
            LOG.warn("Nexum skill register failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime Skill 注册失败");
        }
    }

    @Override
    public void enable(String sessionId, String skillId) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session skill enable started target={}", runtimeUrl);
        try {
            send("PUT", "/api/nexum/session/" + encode(sessionId) + "/skills/" + encode(skillId), null);
            LOG.debug("Nexum session skill enable completed durationMs={}", elapsedMs(startedAt));
        } catch (IOException exception) {
            LOG.warn("Nexum session skill enable failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话 Skill 启用失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session skill enable interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) throw projectException;
            LOG.warn("Nexum session skill enable failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话 Skill 启用失败");
        }
    }

    private JsonNode send(String method, String path, ObjectNode body)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(runtimeUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        HttpRequest request = body == null
                ? builder.method(method, HttpRequest.BodyPublishers.noBody()).build()
                : builder.method(method, HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body))).build();
        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw unavailable("Runtime Skill 请求失败");
        }
        return response.body().length == 0 ? objectMapper.createObjectNode()
                : objectMapper.readTree(response.body());
    }

    private ProjectException unavailable(String reason) {
        return new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE, Map.of("reason", reason));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String trimTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private long elapsedMs(long startedAt) {
        return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
    }
}
