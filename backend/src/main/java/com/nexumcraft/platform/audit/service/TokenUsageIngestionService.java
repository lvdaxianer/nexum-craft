package com.nexumcraft.platform.audit.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.audit.domain.TokenUsageEvent;
import com.nexumcraft.platform.audit.repository.TokenUsageEventRepository;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.DateTimeException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** 校验、归一化并幂等保存 Runtime 的 Token 用量事件。 */
@Service
public class TokenUsageIngestionService {
    private static final String PROTOCOL = "nexum.plugin-hook.v1";
    private static final String EVENT_TYPE = "run.usage";
    private final ObjectMapper objectMapper;
    private final TokenUsageEventRepository repository;
    private final PlatformUserRepository userRepository;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final String sinkToken;

    /**
     * 创建 Token 用量接收服务。
     *
     * @param objectMapper JSON 解析器
     * @param repository 用量明细仓储
     * @param userRepository 用户仓储
     * @param projectRepository 项目仓储
     * @param workspaceRepository 工作区仓储
     * @param sinkToken Runtime 内部共享密钥
     */
    public TokenUsageIngestionService(
            ObjectMapper objectMapper,
            TokenUsageEventRepository repository,
            PlatformUserRepository userRepository,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            @Value("${nexum.usage.sink-token:${nexum.bridge.token:}}") String sinkToken) {
        this.objectMapper = objectMapper;
        this.repository = repository;
        this.userRepository = userRepository;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.sinkToken = sinkToken == null ? "" : sinkToken.trim();
    }

    /**
     * 校验并幂等接收一条 Runtime 用量事件。
     *
     * @param authorization Runtime 共享密钥请求头
     * @param event Hook 事件信封
     * @return 已保存或已存在的用量明细
     * @throws TokenUsageException 认证、上下文或事件格式不合法时抛出
     */
    public TokenUsageEvent ingest(String authorization, JsonNode event) {
        requireAuthorized(authorization);
        ParsedUsage parsed = parse(event);
        validateContext(parsed);
        Optional<TokenUsageEvent> existing = repository.findByPlatformIdAndEventIdAndRunId(
                parsed.platformId(), parsed.eventId(), parsed.runId());
        if (existing.isPresent()) return existing.get();
        return saveIdempotently(parsed);
    }

    private TokenUsageEvent saveIdempotently(ParsedUsage parsed) {
        TokenUsageEvent entity = parsed.toEntity();
        try {
            return repository.saveAndFlush(entity);
        } catch (DataIntegrityViolationException exception) {
            return repository.findByPlatformIdAndEventIdAndRunId(
                            parsed.platformId(), parsed.eventId(), parsed.runId())
                    .orElseThrow(() -> new TokenUsageException(
                            ApiErrorCode.CONFLICT, Map.of("reason", "Token 用量事件重复写入")));
        }
    }

    private void requireAuthorized(String authorization) {
        String candidate = authorization == null ? "" : authorization.trim();
        String expected = "Bearer " + sinkToken;
        if (sinkToken.isEmpty() || !constantTimeEquals(expected, candidate)) {
            throw new TokenUsageException(ApiErrorCode.UNAUTHORIZED, Map.of());
        }
    }

    private boolean constantTimeEquals(String expected, String candidate) {
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
    }

    private ParsedUsage parse(JsonNode event) {
        if (event == null || !event.isObject()) throw invalid("event", "事件必须是对象");
        requiredText(event, "protocol", PROTOCOL);
        requiredText(event, "eventType", EVENT_TYPE);
        String eventId = boundedText(event, "eventID");
        String runId = boundedText(event, "runID");
        String sessionId = boundedText(event, "sessionID");
        Instant occurredAt = parseInstant(event.path("occurredAt").asText(null));
        JsonNode context = requiredObject(event, "extensionContext");
        JsonNode data = optionalObject(event, "data");
        return new ParsedUsage(
                requiredText(context, "platformId"),
                eventId,
                runId,
                sessionId,
                requiredUuid(context, "userId"),
                requiredUuid(context, "projectId"),
                requiredUuid(context, "workspaceId"),
                occurredAt,
                requiredCount(data, "modelCalls"),
                optionalCount(data, "promptTokens"),
                optionalCount(data, "completionTokens"),
                optionalCount(data, "contextTokens"),
                optionalCount(data, "totalTokens"));
    }

    private void validateContext(ParsedUsage parsed) {
        if (userRepository.findByPlatformIdAndId(parsed.platformId(), parsed.userId()).isEmpty()
                || projectRepository.findByPlatformIdAndIdAndDeletedFalse(parsed.platformId(), parsed.projectId()).isEmpty()
                || workspaceRepository.findByPlatformIdAndId(parsed.platformId(), parsed.workspaceId()).isEmpty()) {
            throw invalid("extensionContext", "平台上下文不存在或不属于当前平台");
        }
    }

    private JsonNode requiredObject(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || !value.isObject()) throw invalid(field, "字段必须是对象");
        return value;
    }

    private JsonNode optionalObject(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null) return objectMapper.createObjectNode();
        if (!value.isObject()) throw invalid(field, "字段必须是对象");
        return value;
    }

    private String boundedText(JsonNode parent, String field) {
        String value = parent.path(field).asText("").trim();
        if (value.isEmpty() || value.length() > 128) throw invalid(field, "字段不能为空且长度不能超过 128");
        return value;
    }

    private String requiredText(JsonNode parent, String field) {
        return requiredText(parent, field, null);
    }

    private String requiredText(JsonNode parent, String field, String expected) {
        String value = parent.path(field).asText("").trim();
        if (value.isEmpty() || expected != null && !expected.equals(value)) {
            throw invalid(field, "字段值不合法");
        }
        return value;
    }

    private UUID requiredUuid(JsonNode parent, String field) {
        try {
            return UUID.fromString(requiredText(parent, field));
        } catch (IllegalArgumentException exception) {
            throw invalid(field, "字段必须是 UUID");
        }
    }

    private int requiredCount(JsonNode parent, String field) {
        Long value = optionalCount(parent, field);
        if (value == null || value > Integer.MAX_VALUE) throw invalid(field, "字段必须是非负整数");
        return value.intValue();
    }

    private Long optionalCount(JsonNode parent, String field) {
        JsonNode value = parent.get(field);
        if (value == null || value.isNull()) return null;
        if (!value.canConvertToLong() || value.longValue() < 0) throw invalid(field, "字段必须是非负整数");
        return value.longValue();
    }

    private Instant parseInstant(String value) {
        try {
            if (value == null || value.isBlank()) throw new DateTimeException("missing");
            return Instant.parse(value);
        } catch (DateTimeException exception) {
            throw invalid("occurredAt", "字段必须是 ISO-8601 时间");
        }
    }

    private TokenUsageException invalid(String field, String reason) {
        return new TokenUsageException(ApiErrorCode.VALIDATION_ERROR, Map.of(field, reason));
    }

    private record ParsedUsage(
            String platformId,
            String eventId,
            String runId,
            String sessionId,
            UUID userId,
            UUID projectId,
            UUID workspaceId,
            Instant occurredAt,
            int modelCalls,
            Long promptTokens,
            Long completionTokens,
            Long contextTokens,
            Long totalTokens) {
        private TokenUsageEvent toEntity() {
            Long resolvedTotal = totalTokens;
            if (resolvedTotal == null && promptTokens != null && completionTokens != null) {
                resolvedTotal = promptTokens + completionTokens;
            }
            return new TokenUsageEvent(
                    platformId, eventId, runId, sessionId, userId, projectId, workspaceId,
                    occurredAt, modelCalls, promptTokens, completionTokens, contextTokens, resolvedTotal);
        }
    }
}
