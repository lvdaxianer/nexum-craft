package com.nexumcraft.platform.session.web;

import java.util.UUID;

/**
 * 快速会话批量动作中的单项失败结果。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record BatchSessionActionFailure(UUID id, String errorCode, String message) {
}
