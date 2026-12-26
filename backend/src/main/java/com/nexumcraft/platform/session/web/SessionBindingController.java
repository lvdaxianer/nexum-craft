package com.nexumcraft.platform.session.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.service.SessionBindingService;
import com.nexumcraft.platform.session.service.WorkspacePersonalSkillSyncService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供工作区对应的 Nexum 会话恢复入口。 */
@RestController
@Validated
@RequestMapping("/api/v1/workspaces")
public class SessionBindingController {
    private final SessionBindingService bindingService;
    private final WorkspacePersonalSkillSyncService personalSkillSyncService;

    public SessionBindingController(
            SessionBindingService bindingService,
            WorkspacePersonalSkillSyncService personalSkillSyncService) {
        this.bindingService = bindingService;
        this.personalSkillSyncService = personalSkillSyncService;
    }

    @GetMapping("/{workspaceId}/session")
    public ApiResponse<SessionBindingResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId) {
        SessionBinding binding = bindingService.getOrCreate(actor, workspaceId);
        return ApiResponse.success(SessionBindingResponse.from(binding, bindingService.repositories(actor, workspaceId)));
    }

    @PostMapping("/{workspaceId}/session/archive")
    public ApiResponse<SessionBindingResponse> archive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId) {
        return ApiResponse.success(SessionBindingResponse.from(
                bindingService.archive(actor, workspaceId), bindingService.repositories(actor, workspaceId)));
    }

    @PostMapping("/{workspaceId}/session/restore")
    public ApiResponse<SessionBindingResponse> restore(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId) {
        return ApiResponse.success(SessionBindingResponse.from(
                bindingService.restore(actor, workspaceId), bindingService.repositories(actor, workspaceId)));
    }

    /**
     * 将当前用户的个人 Skill 对账到工作区 Runtime 会话。
     *
     * @param actor 当前认证主体
     * @param workspaceId 工作区标识
     * @return 工作区个人 Skill 同步结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-26
     */
    @PostMapping("/{workspaceId}/session/personal-skills/sync")
    public ApiResponse<WorkspacePersonalSkillSyncResponse> syncPersonalSkills(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId) {
        return ApiResponse.success(personalSkillSyncService.sync(actor, workspaceId));
    }
}
