package com.nexumcraft.platform.audit.domain;

import java.util.UUID;

/**
 * 统一审计事件写入模型，不包含原始请求体或凭证。
 *
 * @param auditType 审计类型
 * @param actorUserId 操作者主键
 * @param actorAccount 操作者账号快照
 * @param action 动作编码
 * @param actionLabel 动作中文名称
 * @param targetType 对象类型编码
 * @param targetTypeLabel 对象类型中文名称
 * @param targetId 对象标识
 * @param targetName 对象名称
 * @param result 结果编码
 * @param traceId 请求链路标识
 * @param clientIp 客户端 IP
 * @param userAgent 客户端 User-Agent
 * @param details 脱敏后的结构化详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
public record AuditEvent(
        AuditType auditType,
        UUID actorUserId,
        String actorAccount,
        String action,
        String actionLabel,
        String targetType,
        String targetTypeLabel,
        String targetId,
        String targetName,
        String result,
        String traceId,
        String clientIp,
        String userAgent,
        String details) {
}
