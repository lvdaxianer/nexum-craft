package com.nexumcraft.platform.session.web;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/**
 * 快速会话批量动作请求。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
public record ConversationSessionBatchRequest(
        @NotEmpty(message = "sessionIds 不能为空")
        @Size(max = 50, message = "sessionIds 数量不能超过 50")
        List<@NotNull(message = "sessionId 不能为空") UUID> sessionIds) {
    /**
     * 服务端允许的单次批量会话数量。
     */
    public static final int MAX_SESSION_IDS = 50;
}
