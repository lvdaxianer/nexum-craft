package com.nexumcraft.platform.settings.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.settings.domain.PlatformSetting;
import com.nexumcraft.platform.settings.repository.PlatformSettingRepository;
import com.nexumcraft.platform.settings.web.PlatformSettingsRequest;
import com.nexumcraft.platform.settings.web.PlatformSettingsResponse;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

class PlatformSettingsServiceTest {
    @TempDir
    Path tempRoot;

    @Test
    void savesOnlyAfterPreparingAUsableRootAndUpdatesRuntimeProperties() {
        PlatformProperties properties = properties("old-root");
        PlatformSettingRepository repository = Mockito.mock(PlatformSettingRepository.class);
        AuditLogRepository auditLogRepository = Mockito.mock(AuditLogRepository.class);
        when(repository.findByPlatformId("platform")).thenReturn(Optional.empty());
        when(repository.saveAndFlush(any(PlatformSetting.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        PlatformSettingsService service = new PlatformSettingsService(
                properties, repository, auditLogRepository);
        PlatformSettingsResponse response = service.update(
                actor(), new PlatformSettingsRequest(tempRoot.resolve("workspace-root").toString(),
                        "docker", 16, 64, 500));

        Path normalizedRoot = tempRoot.resolve("workspace-root").toAbsolutePath().normalize();
        assertEquals(normalizedRoot.toString(), response.rootDirectory());
        assertEquals(normalizedRoot.toString(), properties.getRootDirectory());
        assertEquals(normalizedRoot, Path.of(response.rootDirectory()));
        org.junit.jupiter.api.Assertions.assertTrue(Files.isDirectory(normalizedRoot));
        verify(repository).saveAndFlush(any(PlatformSetting.class));
        verify(auditLogRepository).save(any());
    }

    @Test
    void rejectsBlankRootBeforePersistingSettings() {
        PlatformProperties properties = properties("old-root");
        PlatformSettingRepository repository = Mockito.mock(PlatformSettingRepository.class);
        AuditLogRepository auditLogRepository = Mockito.mock(AuditLogRepository.class);
        PlatformSettingsService service = new PlatformSettingsService(
                properties, repository, auditLogRepository);

        WorkspaceException exception = assertThrows(
                WorkspaceException.class,
                () -> service.update(actor(), new PlatformSettingsRequest("  ", "docker", 16, 64, 500)));

        assertEquals(ApiErrorCode.ROOT_INVALID, exception.getErrorCode());
        verify(repository, never()).saveAndFlush(any());
        verify(auditLogRepository, never()).save(any());
        assertEquals("old-root", properties.getRootDirectory());
    }

    @Test
    void readsPersistedSettingsAndFallsBackToRuntimeDefaults() {
        PlatformProperties properties = properties(tempRoot.toString());
        PlatformSettingRepository repository = Mockito.mock(PlatformSettingRepository.class);
        AuditLogRepository auditLogRepository = Mockito.mock(AuditLogRepository.class);
        PlatformSetting persisted = new PlatformSetting(
                "platform", tempRoot.resolve("persisted").toString(), "podman", 8, 32, 200);
        when(repository.findByPlatformId("platform")).thenReturn(Optional.of(persisted));

        PlatformSettingsService service = new PlatformSettingsService(
                properties, repository, auditLogRepository);
        PlatformSettingsResponse response = service.get(actor());

        assertEquals(persisted.getRootDirectory(), response.rootDirectory());
        assertEquals("podman", response.runtime());
        assertEquals(8, response.cpuQuota());
    }

    private PlatformProperties properties(String root) {
        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId("platform");
        properties.setRootDirectory(root);
        return properties;
    }

    private AuthenticatedUser actor() {
        return new AuthenticatedUser(com.nexumcraft.platform.TestIds.id(7L), "platform", "admin", java.util.Set.of("platform-admin"),
                java.util.Set.of("platform:user:manage"));
    }
}
