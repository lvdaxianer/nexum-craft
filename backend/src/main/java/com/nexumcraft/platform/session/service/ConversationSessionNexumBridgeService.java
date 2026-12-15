package com.nexumcraft.platform.session.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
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
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 将独立会话的 Chat Protocol 和 SSE 受控代理到 Nexum Runtime。 */
@Service
public class ConversationSessionNexumBridgeService {
    private static final Logger LOG = LoggerFactory.getLogger(ConversationSessionNexumBridgeService.class);
    private static final Pattern SESSION_PATH = Pattern.compile(
            "^/(?:api/nexum|api/experimental/nexum)/session/([^/]+)(?:/.*)?$");

    private final ObjectMapper objectMapper;
    private final ConversationSessionRepository sessionRepository;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;

    @Autowired
    public ConversationSessionNexumBridgeService(
            ObjectMapper objectMapper,
            ConversationSessionRepository sessionRepository,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, sessionRepository,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken);
    }

    ConversationSessionNexumBridgeService(
            ObjectMapper objectMapper, ConversationSessionRepository sessionRepository,
            HttpClient httpClient, String runtimeUrl, String runtimeToken) {
        this.objectMapper = objectMapper;
        this.sessionRepository = sessionRepository;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    public void proxy(
            AuthenticatedUser actor, UUID sessionId, String nexumPath,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        ConversationSession session = required(actor, sessionId);
        String path = normalizePath(nexumPath);
        validatePath(session, path, request);
        byte[] body = request.getInputStream().readAllBytes();
        try {
            HttpRequest downstream = buildRequest(path, request, body);
            if (isEventStream(path, request)) {
                proxyEventStream(session, downstream, response);
            } else {
                HttpResponse<byte[]> result = httpClient.send(
                        downstream, HttpResponse.BodyHandlers.ofByteArray());
                copyResponse(result.statusCode(),
                        result.headers().firstValue("content-type").orElse(null), result.body(), response);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw unavailable("Nexum Runtime 请求被中断");
        } catch (IOException exception) {
            if (response.isCommitted()) return;
            throw unavailable("Nexum Runtime 连接失败");
        }
    }

    private ConversationSession required(AuthenticatedUser actor, UUID id) {
        return sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id)
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    private void validatePath(ConversationSession session, String path, HttpServletRequest request) {
        String method = request.getMethod().toUpperCase();
        if (session.isArchived() && !method.equals("GET") && !method.equals("HEAD")) {
            throw new ConversationSessionException(ApiErrorCode.DELIVERY_INVALID_STATE,
                    Map.of("reason", "会话已归档，只允许读取历史和事件"));
        }
        if ((path.equals("/api/nexum/capabilities") || path.equals("/api/nexum/model")
                || path.equals("/api/nexum/skills")) && method.equals("GET")) return;
        if (path.startsWith("/api/nexum/permission/policy")) {
            String requested = request.getParameter("sessionID");
            if (requested != null && !requested.equals(session.getRuntimeSessionId())) rejectPath();
            return;
        }
        Matcher matcher = SESSION_PATH.matcher(path);
        if (matcher.matches() && matcher.group(1).equals(session.getRuntimeSessionId())) return;
        rejectPath();
    }

    private void proxyEventStream(
            ConversationSession session, HttpRequest request, HttpServletResponse response)
            throws IOException, InterruptedException {
        HttpResponse<InputStream> result = httpClient.send(
                request, HttpResponse.BodyHandlers.ofInputStream());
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
            int read;
            while ((read = input.read(buffer)) != -1) {
                output.write(buffer, 0, read);
                output.flush();
                collectSequence(session, lines,
                        new String(buffer, 0, read, StandardCharsets.UTF_8));
            }
        }
    }

    private void collectSequence(ConversationSession session, StringBuilder lines, String chunk) {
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
                    session.recordEventSequence(sequence.longValue());
                    sessionRepository.saveAndFlush(session);
                }
            } catch (IOException ignored) {
                // 单个无法解析的 data 事件不应中断已经建立的 SSE 连接。
            } catch (RuntimeException exception) {
                LOG.warn("quick session event checkpoint failed sessionId={}", session.getId(), exception);
            }
        }
    }

    private HttpRequest buildRequest(String path, HttpServletRequest request, byte[] body) {
        URI target = URI.create(runtimeUrl + path
                + (request.getQueryString() == null ? "" : "?" + request.getQueryString()));
        HttpRequest.Builder builder = HttpRequest.newBuilder(target)
                .timeout(Duration.ofMinutes(10))
                .header("Accept", valueOr(request.getHeader("Accept"), "application/json"));
        copyHeader(request, builder, "Content-Type");
        copyHeader(request, builder, "Last-Event-ID");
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

    private void rejectPath() {
        throw new ConversationSessionException(ApiErrorCode.DELIVERY_INVALID_STATE,
                Map.of("reason", "会话请求路径不在 Runtime Session 白名单中"));
    }

    private ConversationSessionException unavailable(String reason) {
        return new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                Map.of("reason", reason));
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
