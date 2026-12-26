package com.nexumcraft.platform.delivery.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.nexum.NexumRuntimePathPolicy;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** 将同源 Chat Protocol 请求转发到受保护的独立 Nexum Runtime。 */
@Service
public class DeliveryNexumBridgeService {
    private static final Logger LOG = LoggerFactory.getLogger(DeliveryNexumBridgeService.class);
    private static final Pattern SESSION_PATH = Pattern.compile(
            "^/(?:api/nexum|api/experimental/nexum)/session/([^/]+)(?:/.*)?$");
    private static final String JSON_CONTENT_TYPE = "application/json";
    private static final String TOKEN_USAGE_ACTIVATE_PATH = "/api/nexum/plugins/token-usage/activate";

    private final ObjectMapper objectMapper;
    private final DeliveryWorkflowService workflowService;
    private final WorkspaceRepository workspaceRepository;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;
    private final Path workspaceRoot;

    @Autowired
    public DeliveryNexumBridgeService(
            ObjectMapper objectMapper,
            DeliveryWorkflowService workflowService,
            WorkspaceRepository workspaceRepository,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken,
            @Value("${nexum.root-directory:${nexum.workspace-root:/data/nexum}}") String workspaceRoot) {
        this(objectMapper, workflowService, workspaceRepository,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, workspaceRoot);
    }

    public DeliveryNexumBridgeService(
            ObjectMapper objectMapper,
            DeliveryWorkflowService workflowService,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken,
            @Value("${nexum.root-directory:${nexum.workspace-root:/data/nexum}}") String workspaceRoot) {
        this(objectMapper, workflowService, null,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken, workspaceRoot);
    }

    DeliveryNexumBridgeService(
            ObjectMapper objectMapper,
            DeliveryWorkflowService workflowService,
            WorkspaceRepository workspaceRepository,
            HttpClient httpClient,
            String runtimeUrl,
            String runtimeToken,
            String workspaceRoot) {
        this.objectMapper = objectMapper;
        this.workflowService = workflowService;
        this.workspaceRepository = workspaceRepository;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
        this.workspaceRoot = Path.of(workspaceRoot).toAbsolutePath().normalize();
    }

    DeliveryNexumBridgeService(
            ObjectMapper objectMapper,
            DeliveryWorkflowService workflowService,
            HttpClient httpClient,
            String runtimeUrl,
            String runtimeToken,
            String workspaceRoot) {
        this(objectMapper, workflowService, null, httpClient, runtimeUrl, runtimeToken, workspaceRoot);
    }

    public void proxy(
            AuthenticatedUser actor,
            UUID roundId,
            String nexumPath,
            HttpServletRequest request,
            HttpServletResponse response) {
        DeliverySnapshot snapshot = workflowService.snapshot(actor, roundId);
        DeliveryRound round = snapshot.round();
        String path = normalizePath(nexumPath);
        validatePath(actor, roundId, round, path, request);

        try {
            byte[] body = request.getInputStream().readAllBytes();
            if (isSessionCreate(path, request.getMethod())) {
                body = rewriteSessionCreateBody(actor, round, body);
            }
            HttpRequest downstreamRequest = buildRequest(path, request, body);
            if (isEventStream(path, request)) {
                proxyEventStream(actor, roundId, downstreamRequest, response);
            } else {
                proxyJson(actor, roundId, round, path, downstreamRequest, response);
            }
        } catch (IOException exception) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "Nexum Runtime 连接失败"));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DeliveryException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "Nexum Runtime 请求被中断"));
        }
    }

    private void proxyJson(
            AuthenticatedUser actor,
            UUID roundId,
            DeliveryRound round,
            String path,
            HttpRequest request,
            HttpServletResponse response)
            throws IOException, InterruptedException {
        HttpResponse<byte[]> downstream = httpClient.send(
                request, HttpResponse.BodyHandlers.ofByteArray());
        if (downstream.statusCode() >= 200 && downstream.statusCode() < 300
                && isSessionCreate(path, request.method())) {
            String sessionId = bindCreatedSession(actor, roundId, downstream.body());
            activateTokenUsagePlugin(actor, round, sessionId);
        }
        copyResponse(downstream.statusCode(), downstream.headers().firstValue("content-type").orElse(null),
                downstream.body(), response);
    }

    private void proxyEventStream(
            AuthenticatedUser actor,
            UUID roundId,
            HttpRequest request,
            HttpServletResponse response)
            throws IOException, InterruptedException {
        HttpResponse<InputStream> downstream = httpClient.send(
                request, HttpResponse.BodyHandlers.ofInputStream());
        String contentType = downstream.headers().firstValue("content-type")
                .orElse("text/event-stream; charset=utf-8");
        response.setStatus(downstream.statusCode());
        response.setContentType(contentType);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        response.flushBuffer();

        try (InputStream input = downstream.body(); var output = response.getOutputStream()) {
            byte[] buffer = new byte[4096];
            StringBuilder eventData = new StringBuilder();
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                output.flush();
                collectEventData(actor, roundId, eventData,
                        new String(buffer, 0, read, StandardCharsets.UTF_8));
            }
        }
    }

    private void collectEventData(
            AuthenticatedUser actor, UUID roundId, StringBuilder eventData, String chunk) {
        eventData.append(chunk);
        int newline;
        while ((newline = eventData.indexOf("\n")) >= 0) {
            String line = eventData.substring(0, newline).replace("\r", "");
            eventData.delete(0, newline + 1);
            if (line.isEmpty()) {
                continue;
            }
            if (!line.startsWith("data:")) {
                continue;
            }
            String json = line.substring("data:".length()).trim();
            try {
                JsonNode event = objectMapper.readTree(json);
                JsonNode sequence = event == null ? null : event.get("sequence");
                if (sequence != null && sequence.canConvertToLong()) {
                    workflowService.recordNexumSequence(actor, roundId, sequence.longValue());
                }
            } catch (IOException ignored) {
                // 单个无法解析的 SSE data 不应中断已经建立的事件流。
            }
        }
    }

    private byte[] rewriteSessionCreateBody(AuthenticatedUser actor, DeliveryRound round, byte[] body) throws IOException {
        JsonNode parsed = body.length == 0
                ? objectMapper.createObjectNode() : objectMapper.readTree(body);
        if (parsed == null || !parsed.isObject()) {
            throw new DeliveryException(ApiErrorCode.VALIDATION_ERROR);
        }
        Path workspaceDirectory = resolveWorkspaceDirectory(actor, round);
        if (!workspaceDirectory.startsWith(workspaceRoot)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        Files.createDirectories(workspaceDirectory);
        ObjectNode payload = (ObjectNode) parsed;
        payload.put("directory", workspaceDirectory.toString());
        payload.put("goalMode", true);
        payload.set("extensionContext", extensionContext(actor, round));
        return objectMapper.writeValueAsBytes(payload);
    }

    private ObjectNode extensionContext(AuthenticatedUser actor, DeliveryRound round) {
        ObjectNode context = objectMapper.createObjectNode();
        context.put("platformId", actor.platformId());
        context.put("userId", actor.id().toString());
        context.put("workspaceId", round.getWorkspaceId());
        putProjectContext(context, actor, round);
        return context;
    }

    private void putProjectContext(ObjectNode context, AuthenticatedUser actor, DeliveryRound round) {
        if (workspaceRepository == null) return;
        try {
            UUID workspaceId = UUID.fromString(round.getWorkspaceId());
            workspaceRepository.findByPlatformIdAndId(actor.platformId(), workspaceId)
                    .map(WorkspaceConfiguration::getProjectId)
                    .ifPresent(projectId -> context.put("projectId", projectId.toString()));
        } catch (IllegalArgumentException ignored) {
            // 兼容历史交付轮次使用的非 UUID workspace key。
        }
    }

    private Path resolveWorkspaceDirectory(AuthenticatedUser actor, DeliveryRound round) {
        if (workspaceRepository != null) {
            try {
                UUID workspaceId = UUID.fromString(round.getWorkspaceId());
                WorkspaceConfiguration workspace = workspaceRepository
                        .findByPlatformIdAndId(actor.platformId(), workspaceId).orElse(null);
                if (workspace != null) return Path.of(workspace.getPath()).toAbsolutePath().normalize();
            } catch (IllegalArgumentException ignored) {
                // Legacy tests and pre-migration rounds can still use an opaque workspace key.
            }
        }
        return workspaceRoot.resolve(round.getWorkspaceId()).normalize();
    }

    private String bindCreatedSession(
            AuthenticatedUser actor, UUID roundId, byte[] body) throws IOException {
        JsonNode root = objectMapper.readTree(body);
        String sessionId = root.path("data").path("id").asText("").trim();
        if (sessionId.isEmpty()) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "Nexum Runtime 返回的 session 缺少 id"));
        }
        workflowService.bindNexumSession(actor, roundId, sessionId);
        return sessionId;
    }

    private void activateTokenUsagePlugin(AuthenticatedUser actor, DeliveryRound round, String sessionId) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("sessionID", sessionId);
        body.put("source", "automatic");
        try {
            sendRuntimeJson("POST", TOKEN_USAGE_ACTIVATE_PATH, body);
        } catch (IOException exception) {
            logActivationFailure(actor, round, sessionId, exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            logActivationInterrupted(actor, round, sessionId);
        } catch (RuntimeException exception) {
            logActivationFailure(actor, round, sessionId, exception);
        }
    }

    private void sendRuntimeJson(String method, String path, ObjectNode body)
            throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(runtimeUrl + path))
                .timeout(Duration.ofSeconds(30))
                .header("Accept", JSON_CONTENT_TYPE)
                .header("Content-Type", JSON_CONTENT_TYPE);
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        HttpResponse<byte[]> response = httpClient.send(
                builder.method(method, HttpRequest.BodyPublishers.ofByteArray(
                        objectMapper.writeValueAsBytes(body))).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Runtime plugin activation returned HTTP " + response.statusCode());
        }
    }

    private void logActivationFailure(
            AuthenticatedUser actor, DeliveryRound round, String sessionId, Exception exception) {
        LOG.warn("Nexum token usage plugin activation failed platformId={} workspaceId={} sessionId={}",
                actor.platformId(), round.getWorkspaceId(), sessionId, exception);
    }

    private void logActivationInterrupted(AuthenticatedUser actor, DeliveryRound round, String sessionId) {
        LOG.warn("Nexum token usage plugin activation interrupted platformId={} workspaceId={} sessionId={}",
                actor.platformId(), round.getWorkspaceId(), sessionId);
    }

    private HttpRequest buildRequest(String path, HttpServletRequest request, byte[] body) {
        URI target = URI.create(runtimeUrl + path
                + (request.getQueryString() == null ? "" : "?" + request.getQueryString()));
        HttpRequest.Builder builder = HttpRequest.newBuilder(target)
                .timeout(Duration.ofMinutes(10))
                .header("Accept", valueOr(request.getHeader("Accept"), JSON_CONTENT_TYPE));
        if (!runtimeToken.isEmpty()) {
            builder.header("Authorization", "Bearer " + runtimeToken);
        }
        String contentType = request.getContentType();
        if (contentType != null) {
            builder.header("Content-Type", contentType);
        }
        String idempotencyKey = request.getHeader("Idempotency-Key");
        if (idempotencyKey != null && !idempotencyKey.isBlank()) {
            builder.header("Idempotency-Key", idempotencyKey);
        }
        String chunkSha256 = request.getHeader("x-chunk-sha256");
        if (chunkSha256 != null && !chunkSha256.isBlank()) {
            builder.header("x-chunk-sha256", chunkSha256);
        }
        if (request.getMethod().equalsIgnoreCase("GET")
                || request.getMethod().equalsIgnoreCase("HEAD")) {
            return builder.method(request.getMethod(), HttpRequest.BodyPublishers.noBody()).build();
        }
        return builder.method(request.getMethod(), HttpRequest.BodyPublishers.ofByteArray(body)).build();
    }

    private void validatePath(
            AuthenticatedUser actor,
            UUID roundId,
            DeliveryRound round,
            String path,
            HttpServletRequest request) {
        String method = request.getMethod().toUpperCase();
        if (isSessionCreate(path, method)) {
            if (round.getNexumSessionId() != null) {
                throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
            }
            return;
        }
        if (NexumRuntimePathPolicy.isReadOnlyMetadataPath(path, method)) {
            return;
        }
        if (path.startsWith("/api/nexum/permission/policy")) {
            requireBoundSession(round);
            String requestedSession = request.getParameter("sessionID");
            if (requestedSession != null && !requestedSession.equals(round.getNexumSessionId())) {
                throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
            }
            return;
        }
        Matcher matcher = SESSION_PATH.matcher(path);
        if (matcher.matches()) {
            requireBoundSession(round);
            if (!matcher.group(1).equals(round.getNexumSessionId())) {
                throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE,
                        Map.of("roundId", roundId));
            }
            return;
        }
        throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE,
                Map.of("reason", "Chat Protocol 路径不在交付 bridge 白名单中"));
    }

    private void requireBoundSession(DeliveryRound round) {
        if (round.getNexumSessionId() == null || round.getNexumSessionId().isBlank()) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
    }

    private boolean isSessionCreate(String path, String method) {
        return method.equalsIgnoreCase("POST")
                && (path.equals("/api/nexum/session")
                || path.equals("/api/experimental/nexum/session"));
    }

    private boolean isEventStream(String path, HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return path.endsWith("/events") || (accept != null && accept.contains("text/event-stream"));
    }

    private void copyResponse(
            int status, String contentType, byte[] body, HttpServletResponse response) throws IOException {
        response.setStatus(status);
        if (contentType != null) {
            response.setContentType(contentType);
        }
        response.getOutputStream().write(body);
    }

    private String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        return path.startsWith("/") ? path : "/" + path;
    }

    private String trimTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
