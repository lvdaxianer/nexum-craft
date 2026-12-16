package com.nexumcraft.platform.audit.web;

import java.time.Instant;
import java.util.UUID;

/**
 * 对外暴露的审计记录摘要与安全详情。
 *
 * @param id 审计记录主键
 * @param createdAt 创建时间
 * @param actorName 操作者名称
 * @param actorUserId 操作者主键
 * @param action 操作编码
 * @param targetType 目标类型
 * @param targetId 目标标识
 * @param result 操作结果
 * @param traceId 请求链路标识
 * @param details 脱敏后的详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public record AuditLogResponse(
        UUID id,
        Instant createdAt,
        String actorName,
        UUID actorUserId,
        String action,
        String targetType,
        String targetId,
        String result,
        String traceId,
        String details) {
}
