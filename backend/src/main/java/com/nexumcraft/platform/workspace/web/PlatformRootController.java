package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 提供项目创建向导使用的根目录健康状态。 */
@RestController
@RequestMapping("/api/v1/platform")
public class PlatformRootController {
    private final PlatformProperties properties;

    public PlatformRootController(PlatformProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/root-status")
    public PlatformRootStatusResponse status() {
        String configuredRoot = properties.getRootDirectory();
        if (configuredRoot == null || configuredRoot.isBlank()) {
            return new PlatformRootStatusResponse(false, false, "ROOT_INVALID", "平台根目录尚未配置");
        }
        try {
            new PlatformRootService(configuredRoot).ensureUsable();
            return new PlatformRootStatusResponse(true, true, "READY", "平台根目录可用");
        } catch (WorkspaceException exception) {
            return new PlatformRootStatusResponse(true, false,
                    exception.getErrorCode().code(), exception.getErrorCode().message());
        }
    }
}
