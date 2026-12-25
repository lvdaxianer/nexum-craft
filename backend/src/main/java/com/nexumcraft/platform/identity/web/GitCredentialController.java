package com.nexumcraft.platform.identity.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.identity.service.GitCredentialService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 当前登录用户的 Git 凭据 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/account/git-credentials")
public class GitCredentialController {
    private final GitCredentialService service;

    public GitCredentialController(GitCredentialService service) {
        this.service = service;
    }

    /** 查询当前用户自己的 Git 凭据摘要。 */
    @GetMapping
    public ApiResponse<List<GitCredentialResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.list(actor));
    }

    /**
     * 复制当前用户自己的 Git 主密钥。
     *
     * @param actor 当前登录用户
     * @param id Git 凭据标识
     * @return 不缓存的主密钥响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-25
     */
    @PostMapping("/{id}/secret/copy")
    public ResponseEntity<ApiResponse<String>> copySecret(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(service.copySecret(actor, id)));
    }

    /** 创建当前用户的 Git 凭据。 */
    @PostMapping
    public ResponseEntity<ApiResponse<GitCredentialResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody GitCredentialRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, request)));
    }

    /** 更新当前用户的 Git 凭据。 */
    @PutMapping("/{id}")
    public ApiResponse<GitCredentialResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody GitCredentialRequest request) {
        return ApiResponse.success(service.update(actor, id, request));
    }

    /** 切换当前用户 Git 凭据的启用状态。 */
    @PostMapping("/{id}/enabled")
    public ApiResponse<GitCredentialResponse> setEnabled(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody GitCredentialEnabledRequest request) {
        return ApiResponse.success(service.setEnabled(actor, id, request.enabled()));
    }

    /** 删除当前用户的 Git 凭据。 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor, @PathVariable UUID id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }
}
