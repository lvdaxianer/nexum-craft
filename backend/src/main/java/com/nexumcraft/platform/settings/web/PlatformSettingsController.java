package com.nexumcraft.platform.settings.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.settings.service.PlatformSettingsService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 平台设置 REST 接口。 */
@RestController
@RequestMapping("/api/v1/platform/settings")
public class PlatformSettingsController {
    private final PlatformSettingsService service;

    public PlatformSettingsController(PlatformSettingsService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<PlatformSettingsResponse> get(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.get(actor));
    }

    @PutMapping
    public ApiResponse<PlatformSettingsResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody PlatformSettingsRequest request) {
        return ApiResponse.success(service.update(actor, request));
    }
}
