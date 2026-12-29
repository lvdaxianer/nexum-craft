package com.nexumcraft.platform.session.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationSessionStatus;
import com.nexumcraft.platform.session.domain.ConversationSessionWorkspace;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionWorkspaceRepository;
import com.nexumcraft.platform.session.repository.ConversationTagRepository;
import com.nexumcraft.platform.session.web.ConversationSessionCreateRequest;
import com.nexumcraft.platform.session.web.ConversationSessionCardResponse;
import com.nexumcraft.platform.session.web.ConversationSessionPageResponse;
import com.nexumcraft.platform.session.web.ConversationSessionResponse;
import com.nexumcraft.platform.session.web.ConversationSessionUpdateRequest;
import com.nexumcraft.platform.session.web.ConversationTagResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 提供快速会话元数据的创建、查询、标题和归档生命周期。 */
@Service
public class ConversationSessionService {
    private static final Logger LOG = LoggerFactory.getLogger(ConversationSessionService.class);
    private static final int MAX_PAGE_SIZE = 100;

    private final ConversationSessionRepository sessionRepository;
    private final ConversationSessionWorkspaceRepository workspaceRepository;
    private final ConversationTagRepository tagRepository;
    private final ConversationSessionTagRepository sessionTagRepository;
    private final ConversationSessionRuntimeProvisioner runtimeProvisioner;

    public ConversationSessionService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            ConversationTagRepository tagRepository,
            ConversationSessionTagRepository sessionTagRepository,
            ConversationSessionRuntimeProvisioner runtimeProvisioner) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.tagRepository = tagRepository;
        this.sessionTagRepository = sessionTagRepository;
        this.runtimeProvisioner = runtimeProvisioner;
    }

    /**
     * 创建会话并把 Runtime 失败转换为可重试的补偿路径。
     *
     * Runtime 初始化是外部 I/O，不能和工作区/会话元数据写入共享一个长事务。
     * Repository 的 saveAndFlush 会各自开启短事务，Runtime 调用发生在两次写入之间。
     */
    public ConversationSessionResponse create(
            AuthenticatedUser actor, ConversationSessionCreateRequest request, String idempotencyKey) {
        String key = requireIdempotencyKey(idempotencyKey);
        String fingerprint = fingerprint(request);
        Optional<ConversationSession> existing = findExisting(actor, "CREATE", key, fingerprint);
        if (existing.isPresent()) return toDetailedResponse(actor, existing.get());
        ConversationSessionWorkspace workspace = createWorkspace(actor, request);
        return provisionAndSave(actor, request, key, fingerprint, workspace);
    }

    private Optional<ConversationSession> findExisting(
            AuthenticatedUser actor, String scope, String key, String fingerprint) {
        return sessionRepository.findByPlatformIdAndOwnerIdAndIdempotencyScopeAndIdempotencyKey(
                        actor.platformId(), actor.id(), scope, key)
                .map(existing -> verifyFingerprint(existing, fingerprint));
    }

    private ConversationSession verifyFingerprint(
            ConversationSession existing, String fingerprint) {
        if (!Objects.equals(existing.getRequestFingerprint(), fingerprint)) {
            throw new ConversationSessionException(ApiErrorCode.IDEMPOTENCY_CONFLICT,
                    Map.of("operation", "CREATE_SESSION"));
        }
        return existing;
    }

    private ConversationSessionWorkspace createWorkspace(
            AuthenticatedUser actor, ConversationSessionCreateRequest request) {
        ConversationSessionWorkspace workspace = new ConversationSessionWorkspace(
                actor.platformId(), actor.id(), request.name(), request.type(), request.branch(),
                "_pending/" + UUID.randomUUID(), List.of());
        return workspaceRepository.saveAndFlush(workspace);
    }

    /** Fork 活动会话并复制其 Runtime 历史、临时工作区和标签。 */
    @Transactional
    public ConversationSessionResponse fork(
            AuthenticatedUser actor, UUID sourceId, String idempotencyKey) {
        String key = requireIdempotencyKey(idempotencyKey);
        String fingerprint = sourceId.toString();
        Optional<ConversationSession> existing = findExisting(actor, "FORK", key, fingerprint);
        if (existing.isPresent()) return toResponse(existing.get());
        ConversationSession source = required(actor, sourceId);
        if (source.isArchived()) {
            throw new ConversationSessionException(ApiErrorCode.CONFLICT,
                    Map.of("reason", "归档会话不可 Fork"));
        }
        ConversationSessionWorkspace sourceWorkspace = workspaceRequired(actor, source.getWorkspaceId());
        ConversationSessionWorkspace targetWorkspace = workspaceRepository.saveAndFlush(
                new ConversationSessionWorkspace(actor.platformId(), actor.id(),
                        forkName(sourceWorkspace.getName()), sourceWorkspace.getType(),
                        sourceWorkspace.getBranch(), "_pending/" + UUID.randomUUID(),
                        sourceWorkspace.getTags()));
        ConversationSessionRuntimeProvisioner.ProvisionedSession provisioned;
        try {
            provisioned = runtimeProvisioner.fork(
                    actor, sourceWorkspace, targetWorkspace, source.getRuntimeSessionId());
            requireProvisioned(provisioned);
        } catch (RuntimeException exception) {
            cleanupAfterFailure(actor, targetWorkspace, null);
            throw exception;
        }
        try {
            ConversationSession target = ConversationSession.fork(
                    actor.platformId(), actor.id(), targetWorkspace.getId(),
                    provisioned.runtimeSessionId(), sourceId, key, fingerprint,
                    source.getTextModelId(), source.getMultimodalModelId());
            ConversationSession saved = sessionRepository.saveAndFlush(target);
            copyTags(sourceId, saved.getId());
            return toDetailedResponse(actor, saved);
        } catch (RuntimeException exception) {
            cleanupAfterFailure(actor, targetWorkspace, provisioned.runtimeSessionId());
            throw exception;
        }
    }

    private void copyTags(UUID sourceId, UUID targetId) {
        var tagIds = sessionTagRepository.findTagIdsBySessionId(sourceId);
        if (tagIds != null) {
            tagIds.forEach(tagId -> sessionTagRepository.add(targetId, tagId));
        }
    }

    private ConversationSessionWorkspace workspaceRequired(AuthenticatedUser actor, UUID id) {
        var workspace = actor.isPlatformAdmin()
                ? workspaceRepository.findByPlatformIdAndId(actor.platformId(), id)
                : workspaceRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id);
        return workspace
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    private String forkName(String name) {
        String suffix = " (Fork)";
        String normalized = name == null || name.isBlank() ? "快速会话工作区" : name.trim();
        return normalized.length() + suffix.length() <= 128
                ? normalized + suffix
                : normalized.substring(0, 128 - suffix.length()) + suffix;
    }

    private ConversationSessionResponse provisionAndSave(
            AuthenticatedUser actor, ConversationSessionCreateRequest request,
            String key, String fingerprint, ConversationSessionWorkspace workspace) {
        ConversationSessionRuntimeProvisioner.ProvisionedSession provisioned;
        try {
            provisioned = runtimeProvisioner.provision(actor, workspace, request);
            requireProvisioned(provisioned);
            // Runtime provisioner writes the real physical root onto the detached workspace
            // entity. Persist it before the session becomes shareable.
            workspaceRepository.saveAndFlush(workspace);
        } catch (RuntimeException exception) {
            cleanupAfterFailure(actor, workspace, null);
            throw exception;
        }
        try {
            ConversationSession session = sessionRepository.saveAndFlush(new ConversationSession(
                    actor.platformId(), actor.id(), workspace.getId(), provisioned.runtimeSessionId(),
                    key, fingerprint, "CREATE", provisioned.textModelId(),
                    provisioned.multimodalModelId()));
            return toResponse(session);
        } catch (RuntimeException exception) {
            cleanupAfterFailure(actor, workspace, provisioned.runtimeSessionId());
            throw exception;
        }
    }

    /** 查询当前用户拥有的分页会话列表。 */
    @Transactional(readOnly = true)
    public ConversationSessionPageResponse list(
            AuthenticatedUser actor, String query, UUID tagId, ConversationSessionStatus status,
            int page, int size, String sort, String direction) {
        validatePage(page, size, direction);
        String normalizedQuery = normalizeQuery(query);
        UUID verifiedTagId = verifyTag(actor, tagId).orElse(null);
        ConversationSessionStatus effectiveStatus = status == null
                ? ConversationSessionStatus.ACTIVE : status;
        Page<ConversationSession> sessions = fetchPage(
                actor, effectiveStatus, normalizedQuery, verifiedTagId, page, size, sort);
        return new ConversationSessionPageResponse(
                toCards(actor, sessions.getContent()),
                sessions.getNumber(), sessions.getSize(), sessions.getTotalElements(),
                sessions.getTotalPages(), sessions.hasNext());
    }

    /**
     * 批量读取当前页的会话标签关系与标签实体，并在内存中按会话 ID 组装卡片。
     *
     * @param actor 当前操作者
     * @param sessions 当前页会话
     * @return 会话卡片
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private List<ConversationSessionCardResponse> toCards(
            AuthenticatedUser actor, List<ConversationSession> sessions) {
        if (sessions.isEmpty()) return List.of();
        List<UUID> sessionIds = sessions.stream().map(ConversationSession::getId).toList();
        var links = sessionTagRepository.findTagLinksBySessionIdIn(sessionIds);
        if (links == null || links.isEmpty()) {
            return sessions.stream()
                    .map(session -> ConversationSessionCardResponse.from(session, List.of()))
                    .toList();
        }
        var tagIds = new HashSet<UUID>();
        var tagIdsBySession = new LinkedHashMap<UUID, List<UUID>>();
        links.forEach(link -> {
            tagIds.add(link.getTagId());
            tagIdsBySession.computeIfAbsent(link.getSessionId(), ignored -> new ArrayList<>())
                    .add(link.getTagId());
        });
        var tags = actor.isPlatformAdmin()
                ? tagRepository.findByPlatformIdAndIdIn(actor.platformId(), tagIds)
                : tagRepository.findByPlatformIdAndOwnerIdAndIdIn(actor.platformId(), actor.id(), tagIds);
        Map<UUID, ConversationTagResponse> tagResponses = tags.stream()
                .collect(java.util.stream.Collectors.toMap(
                        tag -> tag.getId(), ConversationTagResponse::from,
                        (first, ignored) -> first, LinkedHashMap::new));
        return sessions.stream()
                .map(session -> ConversationSessionCardResponse.from(session,
                        tagIdsBySession.getOrDefault(session.getId(), List.of()).stream()
                                .map(tagResponses::get)
                                .filter(Objects::nonNull)
                                .toList()))
                .toList();
    }

    private Page<ConversationSession> fetchPage(
            AuthenticatedUser actor, ConversationSessionStatus status, String query, UUID tagId,
            int page, int size, String sort) {
        PageRequest pageable = PageRequest.of(page, size);
        String sortField = normalizeSort(sort);
        if ("createdAt".equals(sortField)) {
            return actor.isPlatformAdmin()
                    ? sessionRepository.findPageByPlatformCreatedAt(
                            actor.platformId(), status.name(), query, tagId, pageable)
                    : sessionRepository.findPageByCreatedAt(
                            actor.platformId(), actor.id(), status.name(), query, tagId, pageable);
        }
        if ("lastMessageAt".equals(sortField)) {
            return actor.isPlatformAdmin()
                    ? sessionRepository.findPageByPlatformLastMessageAt(
                            actor.platformId(), status.name(), query, tagId, pageable)
                    : sessionRepository.findPageByLastMessageAt(
                            actor.platformId(), actor.id(), status.name(), query, tagId, pageable);
        }
        return actor.isPlatformAdmin()
                ? sessionRepository.findPageByPlatformUpdatedAt(
                        actor.platformId(), status.name(), query, tagId, pageable)
                : sessionRepository.findPageByUpdatedAt(
                        actor.platformId(), actor.id(), status.name(), query, tagId, pageable);
    }

    @Transactional(readOnly = true)
    public ConversationSessionResponse get(AuthenticatedUser actor, UUID id) {
        return toDetailedResponse(actor, required(actor, id));
    }

    /**
     * 为当前用户拥有的快速会话同步最新平台模型配置。
     *
     * @param actor 当前操作者
     * @param id 平台快速会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    public void syncRuntimeModels(AuthenticatedUser actor, UUID id) {
        ConversationSession session = required(actor, id);
        ConversationSessionWorkspace workspace = workspaceRequired(actor, session.getWorkspaceId());
        ConversationSessionRuntimeProvisioner.ModelSelection selection =
                runtimeProvisioner.syncCurrentModels(actor, workspace,
                        session.getTextModelId(), session.getMultimodalModelId());
        if (session.getTextModelId() == null || session.getMultimodalModelId() == null) {
            session.bindModels(selection.textModelId(), selection.multimodalModelId());
            sessionRepository.saveAndFlush(session);
        }
    }

    @Transactional
    public ConversationSessionResponse rename(
            AuthenticatedUser actor, UUID id, ConversationSessionUpdateRequest request) {
        ConversationSession session = required(actor, id);
        session.rename(requireTitle(request.title()));
        return toDetailedResponse(actor, sessionRepository.saveAndFlush(session));
    }

    @Transactional
    public ConversationSessionResponse archive(AuthenticatedUser actor, UUID id) {
        ConversationSession session = required(actor, id);
        session.archive();
        return toDetailedResponse(actor, sessionRepository.saveAndFlush(session));
    }

    @Transactional
    public ConversationSessionResponse restore(AuthenticatedUser actor, UUID id) {
        ConversationSession session = required(actor, id);
        session.restore();
        return toDetailedResponse(actor, sessionRepository.saveAndFlush(session));
    }

    /**
     * 永久删除已归档会话及其受控工作区。
     *
     * @param actor 当前操作者
     * @param id 会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-18
     */
    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        ConversationSession session = required(actor, id);
        if (!session.isArchived()) {
            throw new ConversationSessionException(
                    ApiErrorCode.CONFLICT, Map.of("reason", "仅归档会话允许永久删除"));
        }
        ConversationSessionWorkspace workspace = workspaceRequired(actor, session.getWorkspaceId());
        runtimeProvisioner.cleanup(actor, workspace, session.getRuntimeSessionId());
        sessionTagRepository.deleteBySessionId(id);
        sessionRepository.delete(session);
        workspaceRepository.delete(workspace);
    }

    private ConversationSession required(AuthenticatedUser actor, UUID id) {
        var session = actor.isPlatformAdmin()
                ? sessionRepository.findByPlatformIdAndId(actor.platformId(), id)
                : sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), id);
        return session
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
    }

    private Optional<UUID> verifyTag(AuthenticatedUser actor, UUID tagId) {
        if (tagId == null) return Optional.empty();
        var tag = actor.isPlatformAdmin()
                ? tagRepository.findByPlatformIdAndId(actor.platformId(), tagId)
                : tagRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), tagId);
        tag
                .orElseThrow(() -> new ConversationSessionException(ApiErrorCode.NOT_FOUND));
        return Optional.of(tagId);
    }

    private void validatePage(int page, int size, String direction) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw validation("page/size", "分页范围无效");
        }
        if (direction != null && !direction.isBlank() && !"desc".equalsIgnoreCase(direction)) {
            throw validation("direction", "仅支持 desc");
        }
    }

    private String normalizeQuery(String query) {
        return query == null ? "" : query.trim();
    }

    private ConversationSessionResponse toResponse(ConversationSession session) {
        return toResponse(session, List.of());
    }

    private ConversationSessionResponse toDetailedResponse(
            AuthenticatedUser actor, ConversationSession session) {
        if (session.getId() == null) return toResponse(session);
        var tagIds = sessionTagRepository.findTagIdsBySessionId(session.getId());
        if (tagIds == null || tagIds.isEmpty()) return toResponse(session);
        var tags = (actor.isPlatformAdmin()
                ? tagRepository.findByPlatformIdAndIdIn(actor.platformId(), tagIds)
                : tagRepository.findByPlatformIdAndOwnerIdAndIdIn(actor.platformId(), actor.id(), tagIds))
                .stream().map(ConversationTagResponse::from).toList();
        return toResponse(session, tags);
    }

    /**
     * 将会话元数据和已经解析的标签转换为详情响应；此方法不访问 repository。
     *
     * @param session 会话元数据
     * @param tags 已加载的标签
     * @return 会话详情响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private ConversationSessionResponse toResponse(
            ConversationSession session, List<ConversationTagResponse> tags) {
        return new ConversationSessionResponse(
                session.getId(), session.getTitle(),
                session.getTitleSource() == null ? null : session.getTitleSource().name(),
                session.getStatus() == null ? null : session.getStatus().name(),
                session.getWorkspaceId(), session.getForkedFromId(), session.getLastMessageAt(),
                session.getUpdatedAt(), "", List.copyOf(tags), session.getPersonalSkillVersion());
    }

    private void cleanupAfterFailure(
            AuthenticatedUser actor, ConversationSessionWorkspace workspace, String runtimeSessionId) {
        try {
            runtimeProvisioner.cleanup(actor, workspace, runtimeSessionId);
        } catch (RuntimeException cleanupFailure) {
            LOG.warn("quick session compensation failed workspaceId={}", workspace.getId(), cleanupFailure);
        }
        try {
            workspaceRepository.delete(workspace);
        } catch (RuntimeException cleanupFailure) {
            LOG.warn("quick session metadata compensation failed workspaceId={}", workspace.getId(), cleanupFailure);
        }
    }

    private String requireIdempotencyKey(String value) {
        String key = value == null ? "" : value.trim();
        if (key.isEmpty() || key.length() > 128) {
            throw validation("Idempotency-Key", "幂等键不能为空且长度不能超过 128 个字符");
        }
        return key;
    }

    private String requireTitle(String value) {
        if (value == null || value.isBlank() || value.trim().length() > 255) {
            throw validation("title", "标题不能为空且长度不能超过 255 个字符");
        }
        return value.trim();
    }

    private void requireProvisioned(
            ConversationSessionRuntimeProvisioner.ProvisionedSession provisioned) {
        if (provisioned == null || provisioned.runtimeSessionId() == null
                || provisioned.runtimeSessionId().isBlank()) {
            throw new ConversationSessionException(ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    Map.of("reason", "Runtime 未返回会话标识"));
        }
    }

    private String normalizeSort(String sort) {
        if (sort == null || sort.isBlank()) return "updatedAt";
        return switch (sort.trim()) {
            case "updatedAt", "createdAt", "lastMessageAt" -> sort.trim();
            default -> throw validation("sort", "不支持的排序字段");
        };
    }

    private ConversationSessionException validation(String field, String message) {
        return new ConversationSessionException(ApiErrorCode.VALIDATION_ERROR,
                Map.of("field", field, "reason", message));
    }

    private String fingerprint(ConversationSessionCreateRequest request) {
        String value = String.join("|", request.name(), request.type().name(), request.branch(),
                Objects.toString(request.sessionPrompt(), ""));
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }
}
