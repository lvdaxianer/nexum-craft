package com.nexumcraft.platform.session.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.service.ProjectException;
import com.nexumcraft.platform.session.domain.SessionBinding;
import com.nexumcraft.platform.session.repository.SessionBindingRepository;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供工作区对应的 Nexum 会话恢复入口。 */
@RestController
@Validated
@RequestMapping("/api/v1/workspaces")
public class SessionBindingController {
    private final SessionBindingRepository repository;

    public SessionBindingController(SessionBindingRepository repository) {
        this.repository = repository;
    }

    @GetMapping("/{workspaceId}/session")
    public SessionBindingResponse get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long workspaceId) {
        SessionBinding binding = repository.findByPlatformIdAndWorkspaceId(actor.platformId(), workspaceId)
                .orElseThrow(() -> new ProjectException(ApiErrorCode.NOT_FOUND));
        return SessionBindingResponse.from(binding);
    }
}
