package com.nexumcraft.platform.mcp.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.web.TraceContext;
import com.nexumcraft.platform.mcp.domain.McpConfig;
import com.nexumcraft.platform.mcp.domain.McpDomainException;
import com.nexumcraft.platform.mcp.domain.McpResource;
import com.nexumcraft.platform.mcp.domain.McpResourceDraft;
import com.nexumcraft.platform.mcp.domain.McpResourceVersion;
import com.nexumcraft.platform.mcp.domain.McpReviewStatus;
import com.nexumcraft.platform.mcp.domain.McpTransportType;
import com.nexumcraft.platform.mcp.repository.McpPlatformRevisionRepository;
import com.nexumcraft.platform.mcp.repository.McpResourceRepository;
import com.nexumcraft.platform.mcp.repository.McpResourceVersionRepository;
import com.nexumcraft.platform.mcp.web.McpEnabledRequest;
import com.nexumcraft.platform.mcp.web.McpResourceResponse;
import com.nexumcraft.platform.mcp.web.McpReviewDecision;
import com.nexumcraft.platform.mcp.web.McpReviewRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * MCP 管理资源的上传、审核、启停、删除和分页服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@Service
public class McpManagementService {
    private static final Logger LOG = LoggerFactory.getLogger(McpManagementService.class);
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_FILE_SIZE = 256 * 1024;
    private final McpResourceRepository resourceRepository;
    private final McpResourceVersionRepository versionRepository;
    private final McpPlatformRevisionRepository revisionRepository;
    private final McpConfigValidator validator;
    private final ObjectMapper objectMapper;
    private final AuditLogWriter auditLogWriter;

    /**
     * 创建 MCP 管理服务。
     *
     * @param resourceRepository 逻辑资源仓储
     * @param versionRepository 不可变版本仓储
     * @param revisionRepository 平台修订仓储
     * @param validator 配置校验器
     * @param objectMapper JSON 序列化器
     * @param auditLogWriter 审计写入器
     */
    public McpManagementService(McpResourceRepository resourceRepository,
                                McpResourceVersionRepository versionRepository,
                                McpPlatformRevisionRepository revisionRepository,
                                McpConfigValidator validator, ObjectMapper objectMapper,
                                AuditLogWriter auditLogWriter) {
        this.resourceRepository = resourceRepository;
        this.versionRepository = versionRepository;
        this.revisionRepository = revisionRepository;
        this.validator = validator;
        this.objectMapper = objectMapper;
        this.auditLogWriter = auditLogWriter;
    }

    /**
     * 校验并创建或追加一个待审核 MCP 版本。
     *
     * @param actor 当前平台操作者
     * @param filename 原始文件名
     * @param contentType 文件媒体类型
     * @param content 配置正文
     * @return 安全资源摘要
     */
    @Transactional
    public McpResourceResponse upload(AuthenticatedUser actor, String filename,
                                      String contentType, byte[] content) {
        requireActor(actor);
        McpConfig config = parse(filename, contentType, content);
        McpResourceDraft draft = draft(config, filename, contentType, content);
        McpResource resource = resourceRepository
                .findByPlatformIdAndNormalizedNameForUpdate(actor.platformId(), normalize(config.name()))
                .orElseGet(() -> McpResource.create(actor.platformId(), draft));
        if (resource.getId() == null) {
            resource = resourceRepository.saveAndFlush(resource);
        }
        McpResourceVersion version = appendVersion(resource, draft);
        saveResource(resource, version);
        bumpRevision(actor.platformId());
        record(actor, "MCP_UPLOADED", resource, "SUCCESS");
        return response(resource);
    }

    /**
     * 返回审核通过且启用的当前版本，供 Runtime 同步全局工具集。
     *
     * @param platformId 已通过内部服务鉴权的平台标识
     * @return 平台级 active-config
     */
    @Transactional(readOnly = true)
    public com.nexumcraft.platform.mcp.web.McpActiveConfigResponse activeConfig(
            String platformId) {
        if (platformId == null || platformId.isBlank()) {
            throw new McpDomainException(ApiErrorCode.UNAUTHORIZED);
        }
        long revision = revisionRepository.findByPlatformId(platformId)
                .map(com.nexumcraft.platform.mcp.domain.McpPlatformRevision::getRevision)
                .orElse(0L);
        List<com.nexumcraft.platform.mcp.web.McpActiveServerResponse> servers =
                versionRepository.findActiveCurrent(platformId, McpReviewStatus.APPROVED)
                        .stream().map(this::activeServer).toList();
        return new com.nexumcraft.platform.mcp.web.McpActiveConfigResponse(
                platformId, revision, servers);
    }

    /**
     * 按平台和状态分页查询 MCP 安全摘要。
     *
     * @param actor 当前平台操作者
     * @param status 生命周期状态
     * @param keyword 名称关键字
     * @param page 页码
     * @param pageSize 页大小
     * @return 分页摘要
     */
    @Transactional(readOnly = true)
    public PageResponse<McpResourceResponse> list(AuthenticatedUser actor, McpReviewStatus status,
                                                   String keyword, int page, int pageSize) {
        requireActor(actor);
        int safePage = Math.max(1, page);
        int safeSize = Math.min(Math.max(1, pageSize), MAX_PAGE_SIZE);
        String safeKeyword = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        var resources = resourceRepository.search(actor.platformId(), status, safeKeyword,
                PageRequest.of(safePage - 1, safeSize, Sort.by(Sort.Direction.DESC, "id")));
        List<McpResourceResponse> items = resources.getContent().stream().map(this::response).toList();
        return PageResponse.of(items, safePage, safeSize, resources.getTotalElements());
    }

    /**
     * 审核 MCP 当前版本，并在通过时自动进入平台全局集合。
     *
     * @param actor 当前审核人
     * @param id MCP 标识
     * @param request 审核请求
     * @return 更新后的摘要
     */
    @Transactional
    public McpResourceResponse review(AuthenticatedUser actor, UUID id, McpReviewRequest request) {
        McpResource resource = locked(actor, id);
        resource.ensureLockVersion(request.resourceLockVersion());
        McpResourceVersion version = currentVersion(resource);
        applyReview(resource, version, request, actor.username());
        saveResource(resource, version);
        bumpRevision(actor.platformId());
        record(actor, "MCP_REVIEWED", resource, "SUCCESS");
        return response(resource);
    }

    /**
     * 启用或停用 MCP，停用会立即从 active-config 移除。
     *
     * @param actor 当前操作者
     * @param id MCP 标识
     * @param request 启停请求
     * @return 更新后的摘要
     */
    @Transactional
    public McpResourceResponse setEnabled(AuthenticatedUser actor, UUID id, McpEnabledRequest request) {
        McpResource resource = locked(actor, id);
        resource.ensureLockVersion(request.resourceLockVersion());
        if (Boolean.TRUE.equals(request.enabled())) resource.enable();
        else resource.disable();
        resourceRepository.saveAndFlush(resource);
        bumpRevision(actor.platformId());
        record(actor, "MCP_ENABLED_CHANGED", resource, "SUCCESS");
        return response(resource);
    }

    /**
     * 逻辑删除已停用的 MCP，版本和审计记录继续保留。
     *
     * @param actor 当前操作者
     * @param id MCP 标识
     * @param resourceLockVersion 资源锁版本
     */
    @Transactional
    public void delete(AuthenticatedUser actor, UUID id, long resourceLockVersion) {
        McpResource resource = locked(actor, id);
        resource.ensureLockVersion(resourceLockVersion);
        resource.delete();
        resourceRepository.saveAndFlush(resource);
        bumpRevision(actor.platformId());
        record(actor, "MCP_DELETED", resource, "SUCCESS");
    }

    private McpConfig parse(String filename, String contentType, byte[] content) {
        if (content == null || content.length == 0 || content.length > MAX_FILE_SIZE) throw invalid();
        String name = filename == null ? "" : filename.trim().toLowerCase(Locale.ROOT);
        boolean yaml = name.endsWith(".yaml") || name.endsWith(".yml")
                || contentType != null && contentType.toLowerCase(Locale.ROOT).contains("yaml");
        return yaml ? validator.validateYaml(new String(content, StandardCharsets.UTF_8))
                : validator.validateJson(new String(content, StandardCharsets.UTF_8));
    }

    private McpResourceDraft draft(McpConfig config, String filename, String contentType, byte[] content) {
        try {
            return new McpResourceDraft(config, safeFilename(filename), safeContentType(contentType),
                    content.length, sha256(content), canonicalJson(config));
        } catch (JsonProcessingException exception) {
            throw invalid();
        }
    }

    private McpResourceVersion appendVersion(McpResource resource, McpResourceDraft draft) {
        long next = versionRepository.countByResourceId(resource.getId()) + 1L;
        List<McpResourceVersion> versions = versionRepository.findByResourceIdOrderByVersionDesc(resource.getId());
        versions.forEach(McpResourceVersion::clearCurrent);
        if (!versions.isEmpty()) versionRepository.saveAll(versions);
        if (resource.getCurrentVersion() < next) resource.switchToPendingVersion(next);
        return McpResourceVersion.create(resource, next, draft);
    }

    private void saveResource(McpResource resource, McpResourceVersion version) {
        resourceRepository.saveAndFlush(resource);
        versionRepository.saveAndFlush(version);
    }

    private void applyReview(McpResource resource, McpResourceVersion version,
                             McpReviewRequest request, String reviewer) {
        if (request.decision() == McpReviewDecision.APPROVE) {
            version.approve(reviewer);
            resource.approve(reviewer);
        } else {
            version.reject(request.comment());
            resource.reject(request.comment());
        }
    }

    private McpResource locked(AuthenticatedUser actor, UUID id) {
        requireActor(actor);
        return resourceRepository.findByPlatformIdAndIdForUpdate(actor.platformId(), id)
                .orElseThrow(() -> new McpDomainException(ApiErrorCode.MCP_NOT_FOUND));
    }

    private McpResourceVersion currentVersion(McpResource resource) {
        return versionRepository.findByResourceIdAndVersion(resource.getId(), resource.getCurrentVersion())
                .orElseThrow(() -> new McpDomainException(ApiErrorCode.MCP_NOT_FOUND));
    }

    private void bumpRevision(String platformId) {
        var state = revisionRepository.findByPlatformId(platformId)
                .orElseGet(() -> com.nexumcraft.platform.mcp.domain.McpPlatformRevision.create(platformId));
        state.advance();
        revisionRepository.saveAndFlush(state);
    }

    private McpResourceResponse response(McpResource resource) {
        long lock = resource.getResourceLockVersion() == null ? 0L : resource.getResourceLockVersion();
        return new McpResourceResponse(resource.getId(), resource.getName(), resource.getDescription(),
                resource.getTransport(), resource.getReviewStatus(), resource.getCurrentVersion(), lock,
                resource.isEnabled(), resource.getReviewComment(), resource.getCreatedAt(), resource.getUpdatedAt());
    }

    private void record(AuthenticatedUser actor, String action, McpResource resource, String result) {
        try {
            auditLogWriter.save(actor.platformId(), new AuditEvent(AuditType.OPERATION, actor.id(),
                    actor.username(), action, action, "MCP", "MCP 服务", String.valueOf(resource.getId()),
                    resource.getName(), result, TraceContext.current().orElse(""), "", "",
                    "{\"version\":" + resource.getCurrentVersion() + "}"));
        } catch (RuntimeException exception) {
            LOG.warn("[MCP审计] audit write failed action={} resourceId={}", action, resource.getId());
        }
    }

    private String canonicalJson(McpConfig config) throws JsonProcessingException {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("name", config.name());
        values.put("description", config.description());
        values.put("transport", config.transport().name());
        if (config.transport() == McpTransportType.HTTP) {
            values.put("url", config.url());
            values.put("headers", config.headers());
        } else {
            values.put("command", config.command());
            values.put("args", config.args());
            values.put("cwd", config.cwd());
            values.put("env", config.env());
        }
        return objectMapper.writeValueAsString(values);
    }

    private String normalize(String value) { return value.trim().toLowerCase(Locale.ROOT); }

    private String safeFilename(String filename) {
        return filename == null || filename.isBlank() ? "mcp-config.json" : filename.trim();
    }

    private String safeContentType(String contentType) {
        return contentType == null || contentType.isBlank() ? "application/json" : contentType.trim();
    }

    private String sha256(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 不可用", exception);
        }
    }

    private void requireActor(AuthenticatedUser actor) {
        if (actor == null || actor.platformId() == null || actor.platformId().isBlank()) {
            throw new McpDomainException(ApiErrorCode.UNAUTHORIZED);
        }
    }

    private McpConfigValidationException invalid() {
        return new McpConfigValidationException("MCP 配置无效");
    }

    private com.nexumcraft.platform.mcp.web.McpActiveServerResponse activeServer(
            McpResourceVersion version) {
        try {
            McpConfig config = validator.validateJson(version.getConfigJson());
            return new com.nexumcraft.platform.mcp.web.McpActiveServerResponse(
                    version.getResource().getId(), version.getResource().getName(),
                    version.getVersion(), config.transport(), config.url(), config.headers(),
                    config.command(), config.args(), config.cwd(), config.env());
        } catch (McpConfigValidationException exception) {
            LOG.error("[MCP全局配置] stored config rejected resourceId={}",
                    version.getResource().getId());
            throw new McpDomainException(ApiErrorCode.MCP_INVALID_RESOURCE);
        }
    }
}
