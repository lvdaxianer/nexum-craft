package com.nexumcraft.platform.audit.service;

import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.domain.AuditLabelCatalog;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 审计事件统一写入器，负责分类、中文语义和安全字段边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
@Service
public class AuditLogWriter {
    private static final int ACTION_LIMIT = 128;
    private static final int TARGET_LIMIT = 128;
    private static final int ACCOUNT_LIMIT = 128;
    private static final int RESULT_LIMIT = 32;
    private static final int TRACE_LIMIT = 64;
    private static final int IP_LIMIT = 64;
    private static final int USER_AGENT_LIMIT = 512;
    private static final int DETAILS_LIMIT = 4000;
    private final AuditLogRepository repository;

    /**
     * 创建统一审计写入器。
     *
     * @param repository 审计仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    public AuditLogWriter(AuditLogRepository repository) {
        this.repository = repository;
    }

    /**
     * 归一化并保存审计事件。
     *
     * @param platformId 平台标识
     * @param event 审计事件
     * @return 已保存的审计记录
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public AuditLog save(String platformId, AuditEvent event) {
        AuditEvent normalized = normalize(event);
        return repository.save(new AuditLog(platformId, normalized));
    }

    /**
     * 归一化审计事件中的用户输入和安全字段。
     *
     * @param event 原始事件
     * @return 受限且脱敏后的事件
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private AuditEvent normalize(AuditEvent event) {
        AuditType auditType = event.auditType() == null ? AuditType.OPERATION : event.auditType();
        return new AuditEvent(auditType, event.actorUserId(), limit(event.actorAccount(), ACCOUNT_LIMIT),
                limit(event.action(), ACTION_LIMIT),
                limit(AuditLabelCatalog.actionLabel(event.action(), event.actionLabel()), ACTION_LIMIT),
                limit(event.targetType(), TARGET_LIMIT),
                limit(AuditLabelCatalog.targetLabel(event.targetType(), event.targetTypeLabel()), TARGET_LIMIT),
                limit(event.targetId(), TARGET_LIMIT), limit(event.targetName(), TARGET_LIMIT),
                limit(event.result(), RESULT_LIMIT), limit(event.traceId(), TRACE_LIMIT), limit(event.clientIp(), IP_LIMIT),
                limit(event.userAgent(), USER_AGENT_LIMIT), limit(sanitize(event.details()), DETAILS_LIMIT));
    }

    /**
     * 限制字符串长度，避免审计元数据无界增长。
     *
     * @param value 原始值
     * @param maxLength 最大长度
     * @return 受限值
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private String limit(String value, int maxLength) {
        if (value == null || value.isBlank()) {
            return "";
        }
        return value.length() <= maxLength ? value.trim() : value.trim().substring(0, maxLength);
    }

    /**
     * 移除认证凭证和敏感配置值。
     *
     * @param details 原始详情
     * @return 脱敏详情
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    private String sanitize(String details) {
        if (details == null || details.isBlank()) {
            return "";
        }
        String sanitized = details.replaceAll(
                "(?i)(\\\"(?:password|token|secret|apiKey|cookie)\\\"\\s*:\\s*\\\")[^\\\"]*(\\\")",
                "$1[REDACTED]$2");
        return sanitized.replaceAll(
                "(?i)((?:password|token|secret|apiKey|cookie)\\s*[:=]\\s*)[^,;\\s}]+",
                "$1[REDACTED]");
    }
}
