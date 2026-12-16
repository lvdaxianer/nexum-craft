package com.nexumcraft.platform.audit.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditLabelCatalog;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.audit.web.AuditLogQuery;
import com.nexumcraft.platform.audit.web.AuditLogResponse;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import java.util.Optional;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 平台范围内的审计记录查询服务。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
@Service
public class AuditLogQueryService {
    private static final int MAX_PAGE_SIZE = 100;
    private final AuditLogRepository repository;
    private final PlatformUserRepository userRepository;
    private final PlatformProperties platformProperties;

    /**
     * 创建审计查询服务。
     *
     * @param repository 审计仓储
     * @param userRepository 用户仓储
     * @param platformProperties 平台配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public AuditLogQueryService(
            AuditLogRepository repository,
            PlatformUserRepository userRepository,
            PlatformProperties platformProperties) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.platformProperties = platformProperties;
    }

    /**
     * 查询当前平台的审计分页。
     *
     * @param query 查询条件
     * @return 审计记录分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> findPage(AuditLogQuery query) {
        int pageSize = Math.min(Math.max(query.pageSize(), 1), MAX_PAGE_SIZE);
        int page = Math.max(query.page(), 1);
        Pageable pageable = PageRequest.of(page - 1, pageSize,
                Sort.by(Sort.Direction.DESC, "createdAt", "id"));
        Page<AuditLog> result = repository.search(
                platformProperties.getPlatformId(), normalize(query.keyword()), normalize(query.result()),
                query.auditType(), pageable);
        Map<UUID, String> actorNames = actorNames(result.getContent());
        return PageResponse.of(result.getContent().stream()
                        .map(entry -> toResponse(entry, actorNames)).toList(),
                page, pageSize, result.getTotalElements());
    }

    /**
     * 查询当前平台的一条审计详情。
     *
     * @param id 审计记录主键
     * @return 审计详情，不存在时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Transactional(readOnly = true)
    public Optional<AuditLogResponse> findById(UUID id) {
        return repository.findByPlatformIdAndId(platformProperties.getPlatformId(), id)
                .map(entry -> toResponse(entry, actorNames(List.of(entry))));
    }

    private AuditLogResponse toResponse(AuditLog entry, Map<UUID, String> actorNames) {
        AuditType auditType = entry.getAuditType() == null ? AuditType.OPERATION : entry.getAuditType();
        String actorAccount = valueOrEmpty(entry.getActorAccount());
        UUID actorUserId = entry.getActorUserId();
        String actorName = actorUserId == null ? null : actorNames.get(actorUserId);
        if (actorName == null || actorName.isBlank()) {
            actorName = actorAccount.isBlank() ? "未知操作者" : actorAccount;
        }
        return new AuditLogResponse(entry.getId(), entry.getCreatedAt(),
                actorName, auditType, actorAccount, actorUserId, entry.getAction(),
                AuditLabelCatalog.actionLabel(entry.getAction(), entry.getActionLabel()),
                entry.getTargetType(),
                AuditLabelCatalog.targetLabel(entry.getTargetType(), entry.getTargetTypeLabel()),
                entry.getTargetId(), entry.getTargetName(), entry.getResult(), entry.getClientIp(),
                entry.getUserAgent(), entry.getTraceId(), safeDetails(entry.getDetails()));
    }

    private Map<UUID, String> actorNames(List<AuditLog> entries) {
        Set<UUID> ids = entries.stream().map(AuditLog::getActorUserId)
                .filter(java.util.Objects::nonNull).collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Map.of();
        }
        return userRepository.findByPlatformIdAndIdIn(platformProperties.getPlatformId(), ids)
                .stream().collect(Collectors.toMap(PlatformUser::getId, PlatformUser::getDisplayName));
    }

    /**
     * 将可选筛选条件归一化为可安全绑定到查询参数的字符串。
     *
     * @param value 原始筛选条件
     * @return 非空且去除首尾空白的筛选条件，否则返回空字符串
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private String normalize(String value) {
        return value == null || value.isBlank() ? "" : value.trim();
    }

    private String safeDetails(String details) {
        if (details == null || details.isBlank()) {
            return "";
        }
        return details.replaceAll(
                "(?i)(\\\"(?:password|token|secret|apiKey)\\\"\\s*:\\s*\\\")[^\\\"]*(\\\")",
                "$1[REDACTED]$2");
    }

    private String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }
}
