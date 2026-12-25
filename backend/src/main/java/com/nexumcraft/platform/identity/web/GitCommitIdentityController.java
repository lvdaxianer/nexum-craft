package com.nexumcraft.platform.identity.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.identity.service.GitCommitIdentityService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 当前登录用户的 Git 提交人身份配置接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-25
 */
@RestController
@Validated
@RequestMapping("/api/v1/account/git-identity")
public class GitCommitIdentityController {
    private final GitCommitIdentityService service;

    public GitCommitIdentityController(GitCommitIdentityService service) {
        this.service = service;
    }

    /** 查询覆盖值及用户管理回退后的最终身份。 */
    @GetMapping
    public ApiResponse<GitCommitIdentityResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.get(actor));
    }

    /** 保存当前用户的可选 Git 提交人覆盖值。 */
    @PutMapping
    public ApiResponse<GitCommitIdentityResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody GitCommitIdentityRequest request) {
        return ApiResponse.success(service.update(actor, request));
    }
}
