package com.nexumcraft.platform.identity.web;

import jakarta.validation.constraints.NotNull;

/** 切换 Git 凭据启用状态的请求。 */
public record GitCredentialEnabledRequest(@NotNull Boolean enabled) {
}
