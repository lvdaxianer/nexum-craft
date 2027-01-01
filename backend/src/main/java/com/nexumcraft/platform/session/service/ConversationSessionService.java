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
import com.nexumcraft.platform.session.web.BatchSessionActionFailure;
import com.nexumcraft.platform.session.web.BatchSessionActionResponse;
import com.nexumcraft.platform.session.web.ConversationSessionBatchRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
import org.springframework.beans.factory.annotation.Autowired;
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
    private final ConversationSessionBatchPersistenceService batchPersistenceService;

    public ConversationSessionService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            ConversationTagRepository tagRepository,
            ConversationSessionTagRepository sessionTagRepository,
            ConversationSessionRuntimeProvisioner runtimeProvisioner) {
        this(sessionRepository, workspaceRepository, tagRepository, sessionTagRepository,
                runtimeProvisioner, new ConversationSessionBatchPersistenceService(
                        sessionRepository, workspaceRepository, sessionTagRepository));
    }

    @Autowired
    public ConversationSessionService(
            ConversationSessionRepository sessionRepository,
            ConversationSessionWorkspaceRepository workspaceRepository,
            ConversationTagRepository tagRepository,
            ConversationSessionTagRepository sessionTagRepository,
            ConversationSessionRuntimeProvisioner runtimeProvisioner,
            ConversationSessionBatchPersistenceService batchPersistenceService) {
        this.sessionRepository = sessionRepository;
        this.workspaceRepository = workspaceRepository;
        this.tagRepository = tagRepository;
        this.sessionTagRepository = sessionTagRepository;
        this.runtimeProvisioner = runtimeProvisioner;
        this.batchPersistenceService = batchPersistenceService;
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
        sessionTagRepository.copyBySessionId(sourceId, targetId);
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
     * 批量归档当前操作者范围内的活动会话。
     *
     * @param actor 当前操作者
     * @param request 批量会话标识请求
     * @return 批量归档结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Transactional
    public BatchSessionActionResponse batchArchive(
            AuthenticatedUser actor, ConversationSessionBatchRequest request) {
        List<UUID> sessionIds = normalizeBatchIds(request);
        List<ConversationSession> sessions = sessionRepository.findBatchForUpdate(
                actor.platformId(), actor.id(), actor.isPlatformAdmin(), sessionIds);
        return archiveBatch(sessionIds, sessions);
    }

    /**
     * 批量永久删除已归档会话；Runtime 清理在数据库事务外逐项执行。
     *
     * @param actor 当前操作者
     * @param request 批量会话标识请求
     * @return 批量删除结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    public BatchSessionActionResponse batchDelete(
            AuthenticatedUser actor, ConversationSessionBatchRequest request) {
        List<UUID> sessionIds = normalizeBatchIds(request);
        List<ConversationSession> sessions = sessionRepository.findBatchByScope(
                actor.platformId(), actor.id(), actor.isPlatformAdmin(), sessionIds);
        BatchDeleteContext context = new BatchDeleteContext(
                actor, sessionsById(sessions), batchWorkspaces(actor, sessions), sessionIds.size());
        for (UUID sessionId : sessionIds) {
            deleteOne(context, sessionId);
        }
        batchPersistenceService.deleteBatch(context.deletableSessions, context.deletableWorkspaces);
        return new BatchSessionActionResponse(
                "DELETE", sessionIds.size(),
                context.deletableSessions.stream().map(ConversationSession::getId).toList(), context.failures);
    }

    /**
     * 汇总批量归档结果并一次性保存状态变更。
     *
     * @param sessionIds 去重后的会话标识
     * @param sessions 当前操作者范围内的会话
     * @return 批量归档结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private BatchSessionActionResponse archiveBatch(
            List<UUID> sessionIds, List<ConversationSession> sessions) {
        ArchiveBatchContext context = new ArchiveBatchContext(
                sessionsById(sessions), sessionIds.size());
        for (UUID sessionId : sessionIds) {
            archiveOne(context, sessionId);
        }
        saveArchivedSessions(sessions, context.successIds);
        return new BatchSessionActionResponse(
                "ARCHIVE", sessionIds.size(), context.successIds, context.failures);
    }

    /**
     * 处理单个会话的归档状态并记录批量结果。
     *
     * @param sessionId 会话标识
     * @param context 批量归档上下文
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private void archiveOne(ArchiveBatchContext context, UUID sessionId) {
        ConversationSession session = context.sessionsById.get(sessionId);
        if (session == null) {
            context.failures.add(failure(sessionId, ApiErrorCode.NOT_FOUND, "会话不存在或不在当前操作范围内"));
            return;
        }
        if (session.getStatus() != ConversationSessionStatus.ACTIVE) {
            context.failures.add(failure(sessionId, ApiErrorCode.CONFLICT, "仅活动会话允许归档"));
            return;
        }
        session.archive();
        context.successIds.add(sessionId);
    }

    /**
     * 一次性保存批量归档成功的会话。
     *
     * @param sessions 当前操作者范围内的会话
     * @param successIds 归档成功的会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private void saveArchivedSessions(List<ConversationSession> sessions, List<UUID> successIds) {
        if (successIds.isEmpty()) {
            return;
        }
        var successIdSet = new HashSet<>(successIds);
        sessionRepository.saveAll(sessions.stream()
                .filter(session -> successIdSet.contains(session.getId())).toList());
    }

    /**
     * 执行单个会话的外部清理并记录批量结果。
     *
     * @param context 批量删除上下文
     * @param sessionId 会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private void deleteOne(BatchDeleteContext context, UUID sessionId) {
        ConversationSession session = context.sessionsById.get(sessionId);
        if (session == null) {
            context.failures.add(failure(sessionId, ApiErrorCode.NOT_FOUND, "会话不存在或不在当前操作范围内"));
            return;
        }
        if (!session.isArchived()) {
            context.failures.add(failure(sessionId, ApiErrorCode.CONFLICT, "仅归档会话允许永久删除"));
            return;
        }
        ConversationSessionWorkspace workspace = context.workspacesById.get(session.getWorkspaceId());
        if (workspace == null) {
            context.failures.add(failure(sessionId, ApiErrorCode.NOT_FOUND, "会话工作区不存在或不在当前操作范围内"));
            return;
        }
        cleanupDeleteCandidate(context, session, workspace);
    }

    /**
     * 清理单个会话的 Runtime 资源并记录失败结果。
     *
     * @param context 批量删除上下文
     * @param session 会话实体
     * @param workspace 工作区实体
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private void cleanupDeleteCandidate(
            BatchDeleteContext context,
            ConversationSession session,
            ConversationSessionWorkspace workspace) {
        try {
            // Runtime 目前仅提供单会话 cleanup；每项结果可独立重试，且不包裹数据库事务。
            runtimeProvisioner.cleanup(context.actor, workspace, session.getRuntimeSessionId());
            context.deletableSessions.add(session);
            context.deletableWorkspaces.add(workspace);
        } catch (ConversationSessionException exception) {
            context.failures.add(new BatchSessionActionFailure(
                    session.getId(), exception.getErrorCode().code(), exception.getMessage()));
        } catch (RuntimeException exception) {
            LOG.warn("[快速会话批量删除] Runtime 清理失败, sessionId={}", session.getId(), exception);
            context.failures.add(failure(session.getId(), ApiErrorCode.DELIVERY_NEXUM_UNAVAILABLE,
                    "Nexum Runtime 暂不可用"));
        }
    }

    /**
     * 一次性读取本批次会话对应的平台工作区。
     *
     * @param actor 当前操作者
     * @param sessions 批次会话
     * @return 按工作区标识索引的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private Map<UUID, ConversationSessionWorkspace> batchWorkspaces(
            AuthenticatedUser actor, List<ConversationSession> sessions) {
        List<UUID> workspaceIds = sessions.stream()
                .map(ConversationSession::getWorkspaceId)
                .filter(Objects::nonNull)
                .distinct().toList();
        if (workspaceIds.isEmpty()) return Map.of();
        return workspaceRepository.findByPlatformIdAndIdIn(actor.platformId(), workspaceIds)
                .stream().collect(java.util.stream.Collectors.toMap(
                        ConversationSessionWorkspace::getId, workspace -> workspace,
                        (first, ignored) -> first, LinkedHashMap::new));
    }

    /**
     * 将会话列表组装为按标识索引的内存映射。
     *
     * @param sessions 会话列表
     * @return 按会话标识索引的会话
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private Map<UUID, ConversationSession> sessionsById(List<ConversationSession> sessions) {
        return sessions.stream().collect(java.util.stream.Collectors.toMap(
                ConversationSession::getId, session -> session,
                (first, ignored) -> first, LinkedHashMap::new));
    }

    /**
     * 校验并去重批量会话标识。
     *
     * @param request 批量会话标识请求
     * @return 去重后的会话标识
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private List<UUID> normalizeBatchIds(ConversationSessionBatchRequest request) {
        if (request == null || request.sessionIds() == null || request.sessionIds().isEmpty()) {
            throw validation("sessionIds", "至少选择一个会话");
        }
        if (request.sessionIds().size() > ConversationSessionBatchRequest.MAX_SESSION_IDS) {
            throw validation("sessionIds", "单次最多操作 50 个会话");
        }
        if (request.sessionIds().stream().anyMatch(Objects::isNull)) {
            throw validation("sessionIds", "sessionId 不能为空");
        }
        return List.copyOf(new LinkedHashSet<>(request.sessionIds()));
    }

    /**
     * 创建标准化的单项失败结果。
     *
     * @param id 会话标识
     * @param errorCode 失败错误码
     * @param message 面向用户的失败消息
     * @return 单项失败结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private BatchSessionActionFailure failure(UUID id, ApiErrorCode errorCode, String message) {
        return new BatchSessionActionFailure(id, errorCode.code(), message);
    }

    /**
     * 批量归档过程的内存上下文。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private static final class ArchiveBatchContext {
        private final Map<UUID, ConversationSession> sessionsById;
        private final List<UUID> successIds;
        private final List<BatchSessionActionFailure> failures;

        /**
         * 创建批量归档上下文。
         *
         * @param sessionsById 会话索引
         * @param expectedSize 批次上限
         */
        private ArchiveBatchContext(Map<UUID, ConversationSession> sessionsById, int expectedSize) {
            this.sessionsById = sessionsById;
            this.successIds = new ArrayList<>(expectedSize);
            this.failures = new ArrayList<>(expectedSize);
        }
    }

    /**
     * 批量删除过程的内存上下文。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    private static final class BatchDeleteContext {
        private final AuthenticatedUser actor;
        private final Map<UUID, ConversationSession> sessionsById;
        private final Map<UUID, ConversationSessionWorkspace> workspacesById;
        private final List<ConversationSession> deletableSessions;
        private final List<ConversationSessionWorkspace> deletableWorkspaces;
        private final List<BatchSessionActionFailure> failures;

        /**
         * 创建批量删除上下文。
         *
         * @param actor 当前操作者
         * @param sessionsById 会话索引
         * @param workspacesById 工作区索引
         * @param expectedSize 批次上限
         */
        private BatchDeleteContext(
                AuthenticatedUser actor,
                Map<UUID, ConversationSession> sessionsById,
                Map<UUID, ConversationSessionWorkspace> workspacesById,
                int expectedSize) {
            this.actor = actor;
            this.sessionsById = sessionsById;
            this.workspacesById = workspacesById;
            this.deletableSessions = new ArrayList<>(expectedSize);
            this.deletableWorkspaces = new ArrayList<>(expectedSize);
            this.failures = new ArrayList<>(expectedSize);
        }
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
