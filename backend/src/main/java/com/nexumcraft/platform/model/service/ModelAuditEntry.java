package com.nexumcraft.platform.model.service;

import java.util.UUID;

/**
 * 模型操作审计事件。
 *
 * @param action 操作编码
 * @param targetId 目标模型主键
 * @param result 操作结果
 * @param details 脱敏详情
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelAuditEntry(String action, UUID targetId, String result, String details) {
}
