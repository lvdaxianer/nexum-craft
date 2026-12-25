package com.nexumcraft.platform.identity.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * 当前用户的 Git 提交人可选覆盖值。空字符串表示清除覆盖并回退到用户管理资料。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
public record GitCommitIdentityRequest(
        @Size(max = 128) String gitName,
        @Email @Size(max = 320) String gitEmail) {
}
