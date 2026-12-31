package com.nexumcraft.platform.session.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.nexum.NexumRuntimePathPolicy;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

/** 将独立会话的 Chat Protocol 和 SSE 受控代理到 Nexum Runtime。 */
@Service
public class ConversationSessionNexumBridgeService {
    private static final Logger LOG = LoggerFactory.getLogger(ConversationSessionNexumBridgeService.class);
    private static final Pattern SESSION_PATH = Pattern.compile(
            "^/(?:api/nexum|api/experimental/nexum)/session/([^/]+)(?:/.*)?$");

    private final ObjectMapper objectMapper;
    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionService conversationSessionService;
    private final HttpClient httpClient;
    private final String runtimeUrl;
    private final String runtimeToken;

    @Autowired
    public ConversationSessionNexumBridgeService(
            ObjectMapper objectMapper,
            ConversationSessionRepository sessionRepository,
            ConversationSessionService conversationSessionService,
            @Value("${nexum.bridge.url:http://127.0.0.1:4317}") String runtimeUrl,
            @Value("${nexum.bridge.token:}") String runtimeToken) {
        this(objectMapper, sessionRepository,
                conversationSessionService,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                runtimeUrl, runtimeToken);
    }

    ConversationSessionNexumBridgeService(
            ObjectMapper objectMapper, ConversationSessionRepository sessionRepository,
            ConversationSessionService conversationSessionService,
            HttpClient httpClient, String runtimeUrl, String runtimeToken) {
        this.objectMapper = objectMapper;
        this.sessionRepository = sessionRepository;
        this.conversationSessionService = conversationSessionService;
        this.httpClient = httpClient;
        this.runtimeUrl = trimTrailingSlash(runtimeUrl);
        this.runtimeToken = runtimeToken == null ? "" : runtimeToken.trim();
    }

    public StreamingResponseBody proxy(
            AuthenticatedUser actor, UUID sessionId, String nexumPath,
            HttpServletRequest request, HttpServletResponse response) throws IOException {
        ConversationSession session = required(actor, sessionId);
        String path = normalizePath(nexumPath);
        String forwardedPath = resolveForwardedPath(session, path, request);
        String forwardedQuery = resolveForwardedQuery(session, request.getQueryString());
        syncPromptModels(actor, sessionId, path, request.getMethod());
        byte[] body = request.getInputStream().readAllBytes();
        try {
            boolean eventStream = isEventStream(path, request);
            HttpRequest downstream = buildRequest(new ForwardedRequest(
                    forwardedPath, forwardedQuery, request, body), eventStream);
            if (eventStream) {
                return output -> proxyEventStream(session, downstream, response, output);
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
            if (response.isCommitted()) return null;
            throw unavailable("Nexum Runtime 连接失败");
        }
        return null;
    }

    private ConversationSession required(AuthenticatedUser actor, UUID id) {
        var session = actor.isPlatformAdmin()
                ? sessionRepository.findByPlatformIdAndId(actor.platformId(), id)
                : sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id);
        return session
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    /**
     * 在快速会话发送 prompt 前同步当前平台模型配置。
     *
     * @param actor 当前操作者
     * @param sessionId 平台快速会话标识
     * @param path 原始 Runtime 路径
     * @param method 原始 HTTP 方法
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private void syncPromptModels(
            AuthenticatedUser actor, UUID sessionId, String path, String method) {
        // 只有真正提交 prompt 时才同步模型，历史和状态读取保持无副作用。
        if ("POST".equalsIgnoreCase(method) && path.endsWith("/prompt")) {
            conversationSessionService.syncRuntimeModels(actor, sessionId);
        }
    }

    /**
     * 校验并转换当前快速会话的 Runtime 请求路径。
     * @param session 当前平台会话
     * @param path 客户端请求路径
     * @param request 原始 HTTP 请求
     * @return 转换后的 Runtime 请求路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String resolveForwardedPath(
            ConversationSession session, String path, HttpServletRequest request) {
        String method = request.getMethod().toUpperCase();
        rejectArchivedWrite(session, method);
        if (isRuntimeMetadataPath(path, method) || isPermissionPolicyPath(path)) return path;
        return resolveSessionPath(session, path);
    }

    /**
     * 拒绝归档会话的写操作。
     * @param session 当前平台会话
     * @param method 原始 HTTP 方法
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private void rejectArchivedWrite(ConversationSession session, String method) {
        if (session.isArchived() && !method.equals("GET") && !method.equals("HEAD")) {
            throw new ConversationSessionException(ApiErrorCode.DELIVERY_INVALID_STATE,
                    Map.of("reason", "会话已归档，只允许读取历史和事件"));
        }
    }

    /**
     * 判断是否为允许公开读取的 Runtime 元数据路径。
     * @param path 请求路径
     * @param method HTTP 方法
     * @return 是否为允许的元数据读取
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private boolean isRuntimeMetadataPath(String path, String method) {
        return NexumRuntimePathPolicy.isReadOnlyMetadataPath(path, method);
    }

    /**
     * 判断是否为权限策略路径。
     * @param path 请求路径
     * @return 是否为权限策略路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private boolean isPermissionPolicyPath(String path) {
        return path.startsWith("/api/nexum/permission/policy");
    }

    /**
     * 校验并转换带会话标识的 Runtime 请求路径。
     * @param session 当前平台会话
     * @param path 请求路径
     * @return 转换后的 Runtime 请求路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String resolveSessionPath(ConversationSession session, String path) {
        Matcher matcher = SESSION_PATH.matcher(path);
        if (!matcher.matches()) {
            rejectPath();
            return path;
        }
        String requested = matcher.group(1);
        // Runtime ID 已经是下游认可的标识，继续保持兼容。
        if (requested.equals(session.getRuntimeSessionId())) return path;
        // 平台 ID 只有在当前用户已加载到会话实体后才允许转换。
        if (requested.equals(String.valueOf(session.getId()))) {
            return replaceSessionId(path, matcher, session.getRuntimeSessionId());
        }
        rejectPath();
        return path;
    }

    private void proxyEventStream(
            ConversationSession session, HttpRequest request, HttpServletResponse response,
            OutputStream output)
            throws IOException {
        HttpResponse<InputStream> result;
        try {
            result = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw unavailable("Nexum Runtime 请求被中断");
        } catch (IOException exception) {
            if (response.isCommitted()) return;
            throw unavailable("Nexum Runtime 连接失败");
        }
        if (isRuntimeAuthFailure(result.statusCode())) {
            closeDownstreamBody(result.body());
            throw unavailable("Nexum Runtime 下游认证失败");
        }
        response.setStatus(result.statusCode());
        response.setContentType(result.headers().firstValue("content-type")
                .orElse("text/event-stream; charset=utf-8"));
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        response.flushBuffer();
        try (InputStream input = result.body()) {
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
                    sessionRepository.advanceEventSequence(
                            session.getPlatformId(), session.getId(), sequence.longValue());
                }
            } catch (IOException ignored) {
                // 单个无法解析的 data 事件不应中断已经建立的 SSE 连接。
            } catch (RuntimeException exception) {
                LOG.warn("quick session event checkpoint failed sessionId={}", session.getId(), exception);
            }
        }
    }

    /**
     * 将平台会话路径中的标识替换为 Runtime 会话标识。
     * @param path 原始 Runtime 请求路径
     * @param matcher 已验证的会话路径匹配结果
     * @param runtimeSessionId Runtime 会话标识
     * @return 替换后的请求路径
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String replaceSessionId(String path, Matcher matcher, String runtimeSessionId) {
        return path.substring(0, matcher.start(1)) + runtimeSessionId
                + path.substring(matcher.end(1));
    }

    /**
     * 将权限策略 query 中的当前平台会话标识转换为 Runtime 标识。
     * @param session 当前平台会话
     * @param queryString 原始 query
     * @return 转换后的 query
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String resolveForwardedQuery(ConversationSession session, String queryString) {
        if (queryString == null || queryString.isBlank()) return queryString;
        String platformSessionId = String.valueOf(session.getId());
        String runtimeSessionId = session.getRuntimeSessionId();
        return Arrays.stream(queryString.split("&", -1))
                .map(part -> rewriteQueryPart(part, platformSessionId, runtimeSessionId))
                .collect(Collectors.joining("&"));
    }

    /**
     * 重写单个 query 参数并拒绝其他会话标识。
     * @param part 原始 query 参数
     * @param platformSessionId 当前平台会话标识
     * @param runtimeSessionId 当前 Runtime 会话标识
     * @return 重写后的 query 参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String rewriteQueryPart(
            String part, String platformSessionId, String runtimeSessionId) {
        String[] tokens = part.split("=", 2);
        String name = decodeQueryComponent(tokens[0]);
        if (!"sessionID".equals(name)) return part;
        String value = tokens.length == 1 ? "" : decodeQueryComponent(tokens[1]);
        if (!value.equals(platformSessionId) && !value.equals(runtimeSessionId)) rejectPath();
        String encodedRuntimeId = URLEncoder.encode(runtimeSessionId, StandardCharsets.UTF_8);
        return tokens[0] + "=" + encodedRuntimeId;
    }

    /**
     * 解码 query 组件，格式错误时映射为稳定的白名单错误。
     * @param encodedValue 已编码的 query 组件
     * @return 解码后的 query 组件
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private String decodeQueryComponent(String encodedValue) {
        try {
            return URLDecoder.decode(encodedValue, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException exception) {
            rejectPath();
            return encodedValue;
        }
    }

    /**
     * 构造转发到 Runtime 的 HTTP 请求。
     * @param forwardedRequest 已解析的转发请求
     * @param eventStream 是否为长连接事件流
     * @return Runtime HTTP 请求
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private HttpRequest buildRequest(ForwardedRequest forwardedRequest, boolean eventStream) {
        HttpServletRequest request = forwardedRequest.source();
        URI target = URI.create(runtimeUrl + forwardedRequest.path()
                + (forwardedRequest.queryString() == null ? "" : "?" + forwardedRequest.queryString()));
        HttpRequest.Builder builder = HttpRequest.newBuilder(target)
                .header("Accept", valueOr(request.getHeader("Accept"), "application/json"));
        if (!eventStream) {
            // 普通请求保留总超时，SSE 只受连接建立超时约束，避免截断长任务事件流。
            builder.timeout(Duration.ofMinutes(10));
        }
        copyHeader(request, builder, "Content-Type");
        copyHeader(request, builder, "Last-Event-ID");
        copyHeader(request, builder, "Idempotency-Key");
        copyHeader(request, builder, "x-chunk-sha256");
        if (!runtimeToken.isEmpty()) builder.header("Authorization", "Bearer " + runtimeToken);
        if (request.getMethod().equalsIgnoreCase("GET") || request.getMethod().equalsIgnoreCase("HEAD")) {
            return builder.method(request.getMethod(), HttpRequest.BodyPublishers.noBody()).build();
        }
        return builder.method(request.getMethod(),
                HttpRequest.BodyPublishers.ofByteArray(forwardedRequest.body())).build();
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
        // Runtime 的内部认证失败不能透传到浏览器，避免触发错误的用户会话刷新。
        if (isRuntimeAuthFailure(status)) {
            throw unavailable("Nexum Runtime 下游认证失败");
        }
        response.setStatus(status);
        if (contentType != null) response.setContentType(contentType);
        response.getOutputStream().write(body);
    }

    /**
     * 判断 Runtime 是否返回了内部服务认证失败。
     *
     * @param status Runtime HTTP 状态码
     * @return 是否属于需要隔离的认证失败
     */
    private boolean isRuntimeAuthFailure(int status) {
        return status == HttpServletResponse.SC_UNAUTHORIZED
                || status == HttpServletResponse.SC_FORBIDDEN;
    }

    /**
     * 释放尚未透传的 Runtime 响应流。
     *
     * @param body Runtime 响应流
     * @throws IOException 关闭响应流失败
     */
    private void closeDownstreamBody(InputStream body) throws IOException {
        // 认证失败正文只用于释放连接，禁止写入平台响应。
        if (body != null) body.close();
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

    /**
     * 表示已完成会话标识解析的 Runtime 转发请求。
     * @param path Runtime 请求路径
     * @param queryString Runtime 请求 query
     * @param source 原始 HTTP 请求
     * @param body 原始请求体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private record ForwardedRequest(
            String path, String queryString, HttpServletRequest source, byte[] body) {
    }
}
