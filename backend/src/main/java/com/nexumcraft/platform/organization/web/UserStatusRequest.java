package com.nexumcraft.platform.organization.web;

import com.nexumcraft.platform.auth.domain.UserStatus;
import jakarta.validation.constraints.NotNull;

/**
 * 管理员变更用户状态请求。
 *
 * @param status 目标状态
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record UserStatusRequest(@NotNull UserStatus status) {
}
