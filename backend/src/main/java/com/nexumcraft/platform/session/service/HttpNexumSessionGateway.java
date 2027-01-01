package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.identity.service.GitCommitIdentityResolver;
import com.nexumcraft.platform.identity.service.GitCommitIdentityException;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.model.service.ModelCredentialCipher;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPrompt;
import com.nexumcraft.platform.workspace.service.WorkspaceSessionPromptRenderer;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 通过服务端受控 HTTP 边界访问 Nexum Runtime。 */
@Service
public class HttpNexumSessionGateway implements NexumSessionGateway {
    private static final Logger LOG = LoggerFactory.getLogger(HttpNexumSessionGateway.class);
    private static final Duration DEFAULT_REQUEST_TIMEOUT = Duration.ofSeconds(30);
    private static final String SESSION_CREATE_PATH = "/api/nexum/session";
    private static final String SESSION_NOT_FOUND_ERROR_CODE = "NEXUM_SESSION_NOT_FOUND";
    private static final String LEGACY_SESSION_UPDATE_FAILED_ERROR_CODE = "NEXUM_SESSION_UPDATE_FAILED";
    private static final String HTTP_PUT_METHOD = "PUT";
    private static final int HTTP_NOT_FOUND_STATUS = 404;
    private static final int HTTP_INTERNAL_SERVER_ERROR_STATUS = 500;
    private static final String TOKEN_USAGE_ACTIVATE_PATH = "/api/nexum/plugins/token-usage/activate";
    private static final String MODEL_UPSERT_PATH = "/api/experimental/nexum/models";
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;
    private final ModelConfigurationRepository modelRepository;
    private final ModelCredentialCipher credentialCipher;
    private final WorkspaceSessionPromptRenderer promptRenderer;
    private final PlatformUserRepository userRepository;
    private final GitCommitIdentityResolver identityResolver;
    private final Duration requestTimeout;

    @Autowired
    public HttpNexumSessionGateway(
            ObjectMapper objectMapper,
            ModelConfigurationRepository modelRepository,
            ModelCredentialCipher credentialCipher,
            WorkspaceSessionPromptRenderer promptRenderer,
            PlatformUserRepository userRepository,
            GitCommitIdentityResolver identityResolver,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, modelRepository, credentialCipher, promptRenderer,
                DEFAULT_REQUEST_TIMEOUT, userRepository, identityResolver);
    }

    HttpNexumSessionGateway(ObjectMapper objectMapper, String runtimeUrl, String runtimeToken) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, null, null, new WorkspaceSessionPromptRenderer(),
                DEFAULT_REQUEST_TIMEOUT, null, null);
    }

    HttpNexumSessionGateway(
            ObjectMapper objectMapper, ModelConfigurationRepository modelRepository,
            ModelCredentialCipher credentialCipher, String runtimeUrl, String runtimeToken) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, modelRepository, credentialCipher,
                new WorkspaceSessionPromptRenderer(), DEFAULT_REQUEST_TIMEOUT, null, null);
    }

    HttpNexumSessionGateway(
            ObjectMapper objectMapper, String runtimeUrl, String runtimeToken, Duration requestTimeout) {
        this(objectMapper, HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, null, null, new WorkspaceSessionPromptRenderer(), requestTimeout,
                null, null);
    }

    private HttpNexumSessionGateway(
            ObjectMapper objectMapper, HttpClient httpClient, String runtimeUrl,
            String runtimeToken, ModelConfigurationRepository modelRepository,
            ModelCredentialCipher credentialCipher, WorkspaceSessionPromptRenderer promptRenderer,
            Duration requestTimeout, PlatformUserRepository userRepository,
            GitCommitIdentityResolver identityResolver) {
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
        this.modelRepository = modelRepository;
        this.credentialCipher = credentialCipher;
        this.promptRenderer = promptRenderer;
        this.requestTimeout = requestTimeout;
        this.userRepository = userRepository;
        this.identityResolver = identityResolver;
    }

    @Override
    public NexumSessionResult getOrCreate(NexumSessionRequest request) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session create started target={}", runtimeUrl);
        try {
            WorkspaceSessionPrompt prompt = promptRenderer.render(
                    promptContext(request), request.projectPrompt(), request.userPrompt());
            syncModelsInternal(request);
            HttpResponse<byte[]> response = httpClient.send(
                    buildRequest(request, prompt), HttpResponse.BodyHandlers.ofByteArray());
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
            activateTokenUsagePlugin(request, sessionId);
            LOG.debug("Nexum session create completed durationMs={}", elapsedMs(startedAt));
            return new NexumSessionResult(sessionId, 0L);
        } catch (IOException exception) {
            LOG.warn("Nexum session create failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 连接失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session create interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) {
                throw projectException;
            }
            LOG.warn("Nexum session create failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 模型配置同步失败");
        }
    }

    @Override
    public NexumSessionResult fork(String sourceSessionId, Path targetDirectory, String targetName) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session fork started target={} sourceSessionId={}", runtimeUrl, sourceSessionId);
        try {
            ObjectNode body = objectMapper.createObjectNode();
            body.put("directory", targetDirectory.toAbsolutePath().normalize().toString());
            body.put("name", targetName);
            HttpResponse<byte[]> response = httpClient.send(
                    buildJsonRequest("POST", "/api/nexum/session/"
                            + URLEncoder.encode(sourceSessionId, StandardCharsets.UTF_8) + "/fork", body),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warn("Nexum session fork failed status={} durationMs={}",
                        response.statusCode(), elapsedMs(startedAt));
                throw unavailable("Runtime Fork 返回 HTTP " + response.statusCode());
            }
            String sessionId = objectMapper.readTree(response.body()).path("data").path("id")
                    .asText("").trim();
            if (sessionId.isEmpty()) throw unavailable("Runtime Fork 返回的会话缺少 id");
            LOG.debug("Nexum session fork completed durationMs={}", elapsedMs(startedAt));
            return new NexumSessionResult(sessionId, 0L);
        } catch (IOException exception) {
            LOG.warn("Nexum session fork failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime Fork 连接失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session fork interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) throw projectException;
            LOG.warn("Nexum session fork failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime Fork 失败");
        }
    }

    /**
     * 将当前平台模型配置同步到 Runtime 模型目录。
     *
     * @param request 包含平台和模型标识的受控请求
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    @Override
    public void syncModels(NexumSessionRequest request) {
        long startedAt = System.nanoTime();
        LOG.debug("[NexumModelSync] started target={} platformId={}", runtimeUrl, request.platformId());
        try {
            syncModelsInternal(request);
            LOG.debug("[NexumModelSync] completed durationMs={}", elapsedMs(startedAt));
        } catch (IOException exception) {
            LOG.warn("[NexumModelSync] failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 模型配置同步失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("[NexumModelSync] interrupted durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) throw projectException;
            LOG.warn("[NexumModelSync] failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 模型配置同步失败");
        }
    }

    @Override
    public void delete(String sessionId) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session delete started target={} sessionId={}", runtimeUrl, sessionId);
        try {
            HttpResponse<byte[]> response = httpClient.send(
                    buildJsonRequest("DELETE", "/api/nexum/session/"
                            + URLEncoder.encode(sessionId, StandardCharsets.UTF_8), null),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 404) {
                LOG.debug("Nexum session delete already completed sessionId={}", sessionId);
                return;
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                LOG.warn("Nexum session delete failed status={} durationMs={}",
                        response.statusCode(), elapsedMs(startedAt));
                throw unavailable("Runtime 会话清理失败");
            }
            LOG.debug("Nexum session delete completed durationMs={}", elapsedMs(startedAt));
        } catch (IOException exception) {
            LOG.warn("Nexum session delete failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话清理失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session delete interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        }
    }

    /**
     * 取消 Runtime 会话中的活动执行。
     *
     * @param sessionId Runtime 会话标识
     * @author lvdaxianer@yeah.net
     * @date 2027-01-01
     */
    @Override
    public void cancel(String sessionId) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session cancel started target={} sessionId={}", runtimeUrl, sessionId);
        try {
            sendCancelRequest(sessionId, startedAt);
        } catch (IOException exception) {
            LOG.warn("Nexum session cancel failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话取消失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session cancel interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        }
    }

    /**
     * 发送取消请求并处理 Runtime 的幂等响应。
     *
     * @param sessionId Runtime 会话标识
     * @param startedAt 请求开始时间
     * @throws IOException Runtime HTTP 请求失败
     * @throws InterruptedException Runtime 请求被中断
     * @author lvdaxianer@yeah.net
     * @date 2027-01-01
     */
    private void sendCancelRequest(String sessionId, long startedAt)
            throws IOException, InterruptedException {
        HttpResponse<byte[]> response = httpClient.send(
                buildJsonRequest("POST", "/api/nexum/session/"
                        + URLEncoder.encode(sessionId, StandardCharsets.UTF_8) + "/cancel", null),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() == HTTP_NOT_FOUND_STATUS) {
            LOG.debug("Nexum session cancel already completed sessionId={}", sessionId);
            return;
        }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            LOG.warn("Nexum session cancel failed status={} durationMs={}",
                    response.statusCode(), elapsedMs(startedAt));
            throw unavailable("Runtime 会话取消失败");
        }
        LOG.debug("Nexum session cancel completed durationMs={}", elapsedMs(startedAt));
    }

    @Override
    public void updatePrompt(String sessionId, NexumSessionRequest request) {
        long startedAt = System.nanoTime();
        LOG.debug("Nexum session prompt update started target={} sessionId={}", runtimeUrl, sessionId);
        try {
            WorkspaceSessionPrompt prompt = promptRenderer.render(
                    promptContext(request), request.projectPrompt(), request.userPrompt());
            ObjectNode body = objectMapper.createObjectNode();
            body.put("sessionPrompt", prompt.effectivePrompt());
            sendJson("PUT", "/api/nexum/session/"
                    + URLEncoder.encode(sessionId, StandardCharsets.UTF_8), body,
                    "Runtime 会话提示词更新失败");
            LOG.debug("Nexum session prompt update completed durationMs={}", elapsedMs(startedAt));
        } catch (IOException exception) {
            LOG.warn("Nexum session prompt update failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话提示词更新失败");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum session prompt update interrupted durationMs={}", elapsedMs(startedAt));
            throw unavailable("Runtime 请求被中断");
        } catch (RuntimeException exception) {
            if (exception instanceof ProjectException projectException) throw projectException;
            LOG.warn("Nexum session prompt update failed durationMs={}", elapsedMs(startedAt), exception);
            throw unavailable("Runtime 会话提示词更新失败");
        }
    }

    private HttpRequest buildRequest(NexumSessionRequest request, WorkspaceSessionPrompt prompt)
            throws IOException {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("directory", request.workspaceDirectory().toString());
        body.put("name", scenarioName(request));
        body.put("mode", "build");
        body.put("goalMode", true);
        body.put("sessionPrompt", prompt.effectivePrompt());
        body.set("extensionContext", extensionContext(request));
        if (!request.sessionSkills().isEmpty()) {
            body.set("sessionSkills", sessionSkills(request));
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder(
                        URI.create(runtimeUrl + SESSION_CREATE_PATH))
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body)));
        if (!runtimeToken.isEmpty()) {
            builder.header("Authorization", "Bearer " + runtimeToken);
        }
        return builder.build();
    }

    private ArrayNode sessionSkills(NexumSessionRequest request) {
        ArrayNode skills = objectMapper.createArrayNode();
        request.sessionSkills().forEach(skill -> {
            ObjectNode source = objectMapper.createObjectNode();
            source.put("name", skill.name());
            source.put("path", skill.directory().toAbsolutePath().normalize().toString());
            skills.add(source);
        });
        return skills;
    }

    private ObjectNode extensionContext(NexumSessionRequest request) {
        ObjectNode context = objectMapper.createObjectNode();
        context.put("platformId", request.platformId());
        context.put("userId", request.userId().toString());
        if (request.projectId() != null) context.put("projectId", request.projectId().toString());
        context.put("workspaceId", request.workspaceId().toString());
        context.put("scenario", scenarioValue(request));
        context.put("workspaceName", request.workspaceName());
        context.put("projectType",
                request.projectType() == null ? "unknown" : request.projectType().value());
        return context;
    }

    private WorkspaceSessionPromptRenderer.Context promptContext(NexumSessionRequest request) {
        return new WorkspaceSessionPromptRenderer.Context(
                request.workspaceName(), request.workspaceId().toString(),
                request.workspaceDirectory().toString(),
                request.projectType() == null ? ProjectType.FOLDER.value() : request.projectType().value(),
                scenarioValue(request), request.repositories(), commitIdentity(request));
    }

    private String commitIdentity(NexumSessionRequest request) {
        if (userRepository == null || identityResolver == null) {
            return "当前会话由平台终端强制注入提交人身份；未配置完整身份时提交会被拒绝。";
        }
        PlatformUser user = userRepository.findByPlatformIdAndId(request.platformId(), request.userId())
                .orElse(null);
        if (user == null) {
            return "当前用户资料不可用；提交前必须先配置 Git name/email。";
        }
        try {
            GitCommitIdentityResolver.Identity identity = identityResolver.resolve(
                    new GitCommitIdentityResolver.Sources(
                            user.getGitName(), user.getGitEmail(), user.getDisplayName(), user.getEmail()));
            return "当前强制提交人：" + identity.name() + " <" + identity.email() + ">。"
                    + "提交时不得改用其它身份。";
        } catch (GitCommitIdentityException exception) {
            return "当前用户尚未配置完整 Git 提交人身份；提交前必须先补充 Git name/email。";
        }
    }

    private String scenarioValue(NexumSessionRequest request) {
        return request.scenario() == null ? "custom" : request.scenario().value();
    }

    private String scenarioName(NexumSessionRequest request) {
        return "qa".equals(scenarioValue(request)) ? "长期问答会话" : "快速会话";
    }

    private HttpRequest buildJsonRequest(String method, String path, ObjectNode body) throws IOException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(runtimeUrl + path))
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        return body == null
                ? builder.method(method, HttpRequest.BodyPublishers.noBody()).build()
                : builder.method(method, HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body))).build();
    }

    private void activateTokenUsagePlugin(NexumSessionRequest request, String sessionId) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("sessionID", sessionId);
        body.put("source", "automatic");
        try {
            sendJson("POST", TOKEN_USAGE_ACTIVATE_PATH, body);
        } catch (IOException exception) {
            LOG.warn("Nexum token usage plugin activation failed platformId={} projectId={} sessionId={}",
                    request.platformId(), request.projectId(), sessionId, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            LOG.warn("Nexum token usage plugin activation interrupted platformId={} projectId={} sessionId={}",
                    request.platformId(), request.projectId(), sessionId);
        } catch (RuntimeException exception) {
            LOG.warn("Nexum token usage plugin activation failed platformId={} projectId={} sessionId={}",
                    request.platformId(), request.projectId(), sessionId, exception);
        }
    }

    private void syncModelsInternal(NexumSessionRequest request) throws IOException, InterruptedException {
        if (modelRepository == null || credentialCipher == null) return;
        syncModel(findModel(request.platformId(), request.textModelId()), false);
        syncModel(findModel(request.platformId(), request.multimodalModelId()), true);
        setDefaultModel(request.textModelId());
    }

    private ModelConfiguration findModel(String platformId, UUID id) {
        return modelRepository.findByPlatformIdAndId(platformId, id)
                .orElseThrow(() -> unavailable("平台模型不存在"));
    }

    private void syncModel(ModelConfiguration model, boolean multimodal)
            throws IOException, InterruptedException {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("id", String.valueOf(model.getId()));
        body.put("kind", multimodal ? "multimodal" : "llm");
        body.set("capabilities", objectMapper.valueToTree(capabilities(multimodal)));
        body.put("baseUrl", model.getAccessUrl());
        body.put("model", model.getModel());
        body.put("contextWindow", model.getContextWindow());
        body.put("maxOutputTokens", model.getMaxOutputTokens());
        String apiKey = credentialCipher.decrypt(model.getApiKeyCiphertext());
        if (apiKey != null && !apiKey.isBlank()) body.put("credential", apiKey);
        sendJson("PUT", MODEL_UPSERT_PATH, body);
    }

    private void setDefaultModel(UUID modelId) throws IOException, InterruptedException {
        sendJson("PUT", MODEL_UPSERT_PATH + "/"
                + URLEncoder.encode(String.valueOf(modelId), StandardCharsets.UTF_8) + "/default", null);
    }

    private void sendJson(String method, String path, ObjectNode body)
            throws IOException, InterruptedException {
        sendJson(method, path, body, "Runtime 模型配置同步失败");
    }

    private void sendJson(String method, String path, ObjectNode body, String failureReason)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(runtimeUrl + path))
                .timeout(requestTimeout)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json");
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        HttpRequest request = body == null
                ? builder.method(method, HttpRequest.BodyPublishers.noBody()).build()
                : builder.method(method, HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body))).build();
        HttpResponse<byte[]> response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            if (isMissingRuntimeSession(method, path, response)) {
                throw new NexumSessionMissingException();
            }
            throw unavailable(failureReason);
        }
    }

    /**
     * 判断 Runtime 是否报告了绑定会话不存在。
     *
     * @param path Runtime 请求路径
     * @param response Runtime HTTP 响应
     * @return 是否为绑定会话缺失
     * @author lvdaxianer@yeah.net
     */
    private boolean isMissingRuntimeSession(
            String method, String path, HttpResponse<byte[]> response) {
        if (!path.startsWith("/api/nexum/session/")) return false;
        try {
            String errorCode = objectMapper.readTree(response.body()).path("errorCode").asText();
            if (response.statusCode() == HTTP_NOT_FOUND_STATUS) {
                return SESSION_NOT_FOUND_ERROR_CODE.equals(errorCode);
            }
            // nexum-ai 1.3.4 将不存在 Session 的 PUT 更新错误编码为 500。
            return HTTP_PUT_METHOD.equalsIgnoreCase(method)
                    && response.statusCode() == HTTP_INTERNAL_SERVER_ERROR_STATUS
                    && LEGACY_SESSION_UPDATE_FAILED_ERROR_CODE.equals(errorCode);
        } catch (IOException exception) {
            return false;
        }
    }

    private List<String> capabilities(boolean multimodal) {
        return multimodal
                ? List.of("text", "vision", "streaming", "tool_calling")
                : List.of("text", "streaming", "tool_calling");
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
