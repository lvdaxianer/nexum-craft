package com.nexumcraft.platform.settings.service;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.web.TraceContext;
import com.nexumcraft.platform.settings.domain.PlatformSetting;
import com.nexumcraft.platform.settings.repository.PlatformSettingRepository;
import com.nexumcraft.platform.settings.web.PlatformSettingsRequest;
import com.nexumcraft.platform.settings.web.PlatformSettingsResponse;
import com.nexumcraft.platform.workspace.service.PlatformRootService;
import java.nio.file.Path;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 管理平台设置并保证存储边界可用。 */
@Service
public class PlatformSettingsService {
    private static final String SETTINGS_UPDATED = "PLATFORM_SETTINGS_UPDATED";
    private static final String DEFAULT_RUNTIME = "docker";
    private static final int DEFAULT_CPU_QUOTA = 16;
    private static final int DEFAULT_MEMORY_QUOTA = 64;
    private static final int DEFAULT_STORAGE_QUOTA = 500;

    private final PlatformProperties platformProperties;
    private final PlatformSettingRepository repository;
    private final AuditLogRepository auditLogRepository;

    public PlatformSettingsService(
            PlatformProperties platformProperties,
            PlatformSettingRepository repository,
            AuditLogRepository auditLogRepository) {
        this.platformProperties = platformProperties;
        this.repository = repository;
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional(readOnly = true)
    public PlatformSettingsResponse get(AuthenticatedUser actor) {
        return repository.findByPlatformId(actor.platformId())
                .map(this::toResponse)
                .orElseGet(this::runtimeDefaults);
    }

    @Transactional
    public PlatformSettingsResponse update(
            AuthenticatedUser actor,
            PlatformSettingsRequest request) {
        String requestedRoot = request.rootDirectory().trim();
        Path usableRoot = new PlatformRootService(requestedRoot).ensureUsable();
        String normalizedRoot = usableRoot.toString();
        PlatformSetting setting = repository.findByPlatformId(actor.platformId())
                .orElseGet(() -> new PlatformSetting(
                        actor.platformId(), normalizedRoot, request.runtime(), request.cpuQuota(),
                        request.memoryQuota(), request.storageQuota()));
        setting.update(normalizedRoot, request.runtime(), request.cpuQuota(),
                request.memoryQuota(), request.storageQuota());
        PlatformSetting saved = repository.saveAndFlush(setting);
        platformProperties.setRootDirectory(normalizedRoot);
        auditLogRepository.save(new AuditLog(
                actor.platformId(), actor.id(), actor.username(), SETTINGS_UPDATED, "PLATFORM",
                actor.platformId(), "SUCCESS", TraceContext.current().orElse(""),
                "rootDirectory=" + normalizedRoot + ",runtime=" + request.runtime()));
        return toResponse(saved);
    }

    /** 应用启动时恢复数据库中最后一次成功保存的平台设置。 */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional(readOnly = true)
    public void restorePersistedSettings() {
        repository.findByPlatformId(platformProperties.getPlatformId())
                .ifPresent(setting -> platformProperties.setRootDirectory(setting.getRootDirectory()));
    }

    private PlatformSettingsResponse runtimeDefaults() {
        return new PlatformSettingsResponse(
                platformProperties.getRootDirectory(), DEFAULT_RUNTIME,
                DEFAULT_CPU_QUOTA, DEFAULT_MEMORY_QUOTA, DEFAULT_STORAGE_QUOTA);
    }

    private PlatformSettingsResponse toResponse(PlatformSetting setting) {
        return new PlatformSettingsResponse(
                setting.getRootDirectory(), setting.getRuntime(), setting.getCpuQuota(),
                setting.getMemoryQuota(), setting.getStorageQuota());
    }
}
