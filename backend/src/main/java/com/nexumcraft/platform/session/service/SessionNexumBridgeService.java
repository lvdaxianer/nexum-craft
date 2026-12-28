package com.nexumcraft.platform.session.service;

import java.util.UUID;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.nexum.NexumRuntimePathPolicy;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.domain.SessionBindingStatus;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/** 将工作区会话请求受控转发到 Nexum Runtime，浏览器永不接触 Runtime 管理权限。 */
@Service
public class SessionNexumBridgeService {
    private static final Logger LOG = LoggerFactory.getLogger(SessionNexumBridgeService.class);
    private static final Pattern SESSION_PATH = Pattern.compile(
            "^/(?:api/nexum|api/experimental/nexum)/session/([^/]+)(?:/.*)?$");
    private final ObjectMapper objectMapper;
    private final SessionBindingService bindingService;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;

    @Autowired
    public SessionNexumBridgeService(
            ObjectMapper objectMapper,
            SessionBindingService bindingService,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, bindingService,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken);
    }

    SessionNexumBridgeService(
            ObjectMapper objectMapper,
            SessionBindingService bindingService,
            HttpClient httpClient,
            String runtimeUrl,
            String runtimeToken) {
        this.objectMapper = objectMapper;
        this.bindingService = bindingService;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    public void proxy(
            AuthenticatedUser actor,
            UUID workspaceId,
            String nexumPath,
            HttpServletRequest request,
            HttpServletResponse response) throws IOException {
        SessionBinding binding = bindingService.getRequired(actor, workspaceId);
        if (binding.getStatus() == SessionBindingStatus.ARCHIVED) {
            throw new ProjectException(ApiErrorCode.DELIVERY_INVALID_STATE, Map.of("reason", "会话已归档"));
        }
        String path = normalizePath(nexumPath);
        validatePath(binding, path, request);
        syncPromptModels(actor, workspaceId, path, request.getMethod());
        byte[] body = request.getInputStream().readAllBytes();
        HttpRequest downstream = buildRequest(path, request, body);
        try {
            if (isEventStream(path, request)) {
                proxyEventStream(actor, workspaceId, downstream, response);
            } else {
                HttpResponse<byte[]> result = httpClient.send(downstream, HttpResponse.BodyHandlers.ofByteArray());
                copyResponse(result.statusCode(), result.headers().firstValue("content-type").orElse(null), result.body(), response);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw unavailable("Nexum Runtime 请求被中断");
        } catch (IOException exception) {
            if (response.isCommitted()) return;
            throw unavailable("Nexum Runtime 连接失败");
        }
    }

    private void syncPromptModels(
            AuthenticatedUser actor, UUID workspaceId, String path, String method) {
        if ("POST".equalsIgnoreCase(method) && path.endsWith("/prompt")) {
            bindingService.syncRuntimeModels(actor, workspaceId);
        }
    }

    private void proxyEventStream(
            AuthenticatedUser actor, UUID workspaceId,
            HttpRequest request, HttpServletResponse response) throws IOException, InterruptedException {
        HttpResponse<InputStream> result = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        response.setStatus(result.statusCode());
        response.setContentType(result.headers().firstValue("content-type")
                .orElse("text/event-stream; charset=utf-8"));
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        response.flushBuffer();
        try (InputStream input = result.body(); var output = response.getOutputStream()) {
            byte[] buffer = new byte[4096];
            StringBuilder lines = new StringBuilder();
            boolean checkpointFailureLogged = false;
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                output.flush();
                checkpointFailureLogged = collectSequence(actor, workspaceId, lines,
                        new String(buffer, 0, read, StandardCharsets.UTF_8), checkpointFailureLogged);
            }
        }
    }

    private boolean collectSequence(
            AuthenticatedUser actor, UUID workspaceId,
            StringBuilder lines, String chunk, boolean checkpointFailureLogged) {
        lines.append(chunk);
        int newline;
        while ((newline = lines.indexOf("\n")) >= 0) {
            String line = lines.substring(0, newline).replace("\r", "");
            lines.delete(0, newline + 1);
            if (!line.startsWith("data:")) continue;
            try {
                JsonNode event = objectMapper.readTree(line.substring(5).trim());
                JsonNode sequence = event == null ? null : event.get("sequence");
                if (sequence != null && sequence.canConvertToLong()) {
                    try {
                        bindingService.recordEventSequence(actor, workspaceId, sequence.longValue());
                    } catch (DataAccessException exception) {
                        if (!checkpointFailureLogged) {
                            LOG.warn("[Nexum会话] event checkpoint persistence failed, workspaceId={}, sequence={}",
                                    workspaceId, sequence.longValue(), exception);
                            checkpointFailureLogged = true;
                        }
                    }
                }
            } catch (IOException ignored) {
                // 事件流中单个非 JSON data 不应打断已经建立的连接。
            }
        }
        return checkpointFailureLogged;
    }

    private void validatePath(SessionBinding binding, String path, HttpServletRequest request) {
        String method = request.getMethod().toUpperCase();
        if (NexumRuntimePathPolicy.isReadOnlyMetadataPath(path, method)) return;
        if (path.startsWith("/api/nexum/permission/policy")) {
            String requested = request.getParameter("sessionID");
            if (requested != null && !requested.equals(binding.getSessionId())) rejectPath();
            return;
        }
        Matcher matcher = SESSION_PATH.matcher(path);
        if (matcher.matches() && matcher.group(1).equals(binding.getSessionId())) return;
        rejectPath();
    }

    private void rejectPath() {
        throw new ProjectException(ApiErrorCode.DELIVERY_INVALID_STATE,
                Map.of("reason", "会话请求路径不在工作区白名单中"));
    }

    private HttpRequest buildRequest(String path, HttpServletRequest request, byte[] body) {
        URI target = URI.create(runtimeUrl + path
                + (request.getQueryString() == null ? "" : "?" + request.getQueryString()));
        HttpRequest.Builder builder = HttpRequest.newBuilder(target)
                .timeout(Duration.ofMinutes(10))
                .header("Accept", valueOr(request.getHeader("Accept"), "application/json"));
        copyHeader(request, builder, "Content-Type");
        copyHeader(request, builder, "Last-Event-ID");
        copyHeader(request, builder, "Idempotency-Key");
        copyHeader(request, builder, "x-chunk-sha256");
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        if (request.getMethod().equalsIgnoreCase("GET") || request.getMethod().equalsIgnoreCase("HEAD")) {
            return builder.method(request.getMethod(), HttpRequest.BodyPublishers.noBody()).build();
        }
        return builder.method(request.getMethod(), HttpRequest.BodyPublishers.ofByteArray(body)).build();
    }

    private void copyHeader(HttpServletRequest request, HttpRequest.Builder builder, String name) {
        String value = request.getHeader(name);
        if (value != null && !value.isBlank()) builder.header(name, value);
    }

    private boolean isEventStream(String path, HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return path.endsWith("/events") || (accept != null && accept.contains("text/event-stream"));
    }

    private void copyResponse(int status, String contentType, byte[] body, HttpServletResponse response)
            throws IOException {
        response.setStatus(status);
        if (contentType != null) response.setContentType(contentType);
        response.getOutputStream().write(body);
    }

    private ProjectException unavailable(String reason) {
        return new ProjectException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE, Map.of("reason", reason));
    }

    private String normalizePath(String value) {
        if (value == null || value.isBlank()) return "/";
        return value.startsWith("/") ? value : "/" + value;
    }

    private String trimTrailingSlash(String value) {
        String trimmed = value == null ? "" : value.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private String valueOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
