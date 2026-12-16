package com.nexumcraft.platform.audit.web;

import com.nexumcraft.platform.audit.domain.AuditType;
import java.time.Instant;
import java.util.UUID;

/**
 * 对外暴露的审计记录摘要与安全详情。
 *
 * @param id 审计记录主键
 * @param createdAt 创建时间
 * @param actorName 操作者名称
 * @param auditType 审计类型
 * @param actorAccount 操作者账号快照
 * @param actorUserId 操作者主键
 * @param action 操作编码
 * @param actionLabel 动作中文名称
 * @param targetType 目标类型
 * @param targetTypeLabel 对象类型中文名称
 * @param targetId 目标标识
 * @param targetName 对象名称
 * @param result 操作结果
 * @param clientIp 客户端 IP
 * @param userAgent 客户端 User-Agent
 * @param traceId 请求链路标识
 * @param details 脱敏后的详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public record AuditLogResponse(
        UUID id,
        Instant createdAt,
        String actorName,
        AuditType auditType,
        String actorAccount,
        UUID actorUserId,
        String action,
        String actionLabel,
        String targetType,
        String targetTypeLabel,
        String targetId,
        String targetName,
        String result,
        String clientIp,
        String userAgent,
        String traceId,
        String details) {
}
