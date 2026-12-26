package com.nexumcraft.platform.session.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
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
import java.util.List;
import java.util.Map;
import java.util.Set;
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
    private static final Duration SKILL_REQUEST_TIMEOUT = Duration.ofSeconds(8);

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
    public void registerGlobal(String skillName, Path skillDirectory) {
        execute("global skill register", skillName, 1, "Runtime Skill 注册失败",
                () -> send("POST", SKILL_REGISTER_PATH, globalBody(skillName, skillDirectory)));
    }

    @Override
    public void unregisterGlobal(String skillName) {
        execute("global skill unregister", skillName, 1, "Runtime 全局 Skill 注销失败",
                () -> send("DELETE", "/api/nexum/skills/" + encode(skillName), null));
    }

    @Override
    public void addToSession(String sessionId, List<NexumSkillGateway.SessionSkillSource> skills) {
        execute("session skills add", sessionId, skills.size(), "Runtime 会话 Skill 添加失败",
                () -> send("POST", "/api/nexum/session/" + encode(sessionId) + "/skills",
                        sessionBody(skills)));
    }

    @Override
    public void replacePersonalSessionSkills(
            String sessionId, List<String> previousSkillNames,
            List<NexumSkillGateway.SessionSkillSource> skills) {
        execute("session personal skills replace", sessionId,
                skills == null ? 0 : skills.size(),
                "Runtime 个人会话 Skill 替换失败",
                () -> reconcilePersonalSessionSkills(sessionId, previousSkillNames, skills));
    }

    private JsonNode reconcilePersonalSessionSkills(
            String sessionId, List<String> previousSkillNames,
            List<NexumSkillGateway.SessionSkillSource> skills)
            throws IOException, InterruptedException {
        long deadline = System.nanoTime() + SKILL_REQUEST_TIMEOUT.toNanos();
        Set<String> currentNames = skills == null ? Set.of()
                : skills.stream().map(NexumSkillGateway.SessionSkillSource::name)
                        .collect(java.util.stream.Collectors.toSet());
        for (String previousName : previousSkillNames == null ? List.<String>of() : previousSkillNames) {
            if (previousName != null && !previousName.isBlank() && !currentNames.contains(previousName)) {
                send("DELETE", "/api/nexum/session/" + encode(sessionId)
                        + "/skills/" + encode(previousName), null, remaining(deadline));
            }
        }
        if (skills == null || skills.isEmpty()) return objectMapper.createObjectNode();
        return send("POST", "/api/nexum/session/" + encode(sessionId) + "/skills",
                sessionBody(skills), remaining(deadline));
    }

    private ObjectNode globalBody(String skillName, Path skillDirectory) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("name", skillName);
        body.put("path", skillDirectory.toAbsolutePath().normalize().toString());
        return body;
    }

    private ArrayNode sessionBody(List<NexumSkillGateway.SessionSkillSource> skills) {
        return sessionSources(skills);
    }

    private ArrayNode sessionSources(List<NexumSkillGateway.SessionSkillSource> skills) {
        ArrayNode body = objectMapper.createArrayNode();
        skills.forEach(skill -> {
            ObjectNode source = objectMapper.createObjectNode();
            source.put("name", skill.name());
            source.put("path", skill.directory().toAbsolutePath().normalize().toString());
            body.add(source);
        });
        return body;
    }

    private void execute(String operation, String identifier, int count, String failureMessage,
                         SkillRequest request) {
        long startedAt = System.nanoTime();
        logStarted(operation, identifier, count);
        try {
            request.send();
            logCompleted(startedAt, operation, identifier, count);
        } catch (IOException exception) {
            throw failed(startedAt, operation, identifier, count, failureMessage, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw interrupted(startedAt, operation, identifier, count);
        } catch (RuntimeException exception) {
            throw runtimeFailure(startedAt, operation, identifier, count, failureMessage, exception);
        }
    }

    /**
     * 记录请求开始，避免输出 Skill 本地路径。
     */
    private void logStarted(String operation, String identifier, int count) {
        LOG.debug("Nexum skill request started target={} operation={} identifier={} count={}",
                runtimeUrl, operation, identifier, count);
    }

    /**
     * 记录请求成功和耗时。
     */
    private void logCompleted(long startedAt, String operation, String identifier, int count) {
        LOG.debug("Nexum skill request completed durationMs={} operation={} identifier={} count={}",
                elapsedMs(startedAt), operation, identifier, count);
    }

    /**
     * 记录 IO 失败并返回稳定错误。
     */
    private ProjectException failed(long startedAt, String operation, String identifier,
                                    int count, String failureMessage, Exception exception) {
        LOG.warn("Nexum skill request failed durationMs={} operation={} identifier={} count={}",
                elapsedMs(startedAt), operation, identifier, count, exception);
        return unavailable(failureMessage);
    }

    /**
     * 记录中断并恢复线程中断标记。
     */
    private ProjectException interrupted(long startedAt, String operation, String identifier,
                                         int count) {
        LOG.warn("Nexum skill request interrupted durationMs={} operation={} identifier={} count={}",
                elapsedMs(startedAt), operation, identifier, count);
        return unavailable("Runtime 请求被中断");
    }

    /**
     * 保留已收敛错误，其他运行时异常统一映射。
     */
    private ProjectException runtimeFailure(long startedAt, String operation, String identifier,
                                            int count, String failureMessage, RuntimeException exception) {
        if (exception instanceof ProjectException projectException) return projectException;
        return failed(startedAt, operation, identifier, count, failureMessage, exception);
    }

    @FunctionalInterface
    private interface SkillRequest {
        JsonNode send() throws IOException, InterruptedException;
    }

    private JsonNode send(String method, String path, JsonNode body)
            throws IOException, InterruptedException {
        return send(method, path, body, SKILL_REQUEST_TIMEOUT);
    }

    private JsonNode send(String method, String path, JsonNode body, Duration timeout)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(runtimeUrl + path))
                .timeout(timeout)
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

    private Duration remaining(long deadline) throws IOException {
        long remainingNanos = deadline - System.nanoTime();
        if (remainingNanos <= 0) throw new IOException("Runtime Skill request deadline exceeded");
        return Duration.ofNanos(remainingNanos);
    }

    private ProjectException unavailable(String reason) {
        return new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE, Map.of("reason", reason));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private String trimTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private long elapsedMs(long startedAt) {
        return Duration.ofNanos(System.nanoTime() - startedAt).toMillis();
    }
}
