package com.nexumcraft.platform.session.service;

/** Nexum 会话创建或恢复结果。 */
public record NexumSessionResult(String sessionId, long lastEventSequence) {
}
