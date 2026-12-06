package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceStatus;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 应用启动后检查已有 checkpoint 的工作区目录，标记需要人工触发恢复的工作区。
 *
 * <p>检查只负责发现和标记，不在启动线程中下载 blob，避免存储短暂故障阻塞应用启动。
 */
@Component
public class WorkspaceRecoveryStartupChecker {
    private static final Logger LOG = LoggerFactory.getLogger(WorkspaceRecoveryStartupChecker.class);
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    private final PlatformProperties platformProperties;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionProperties versionProperties;

    /** 创建启动恢复检查器。 */
    public WorkspaceRecoveryStartupChecker(
            PlatformProperties platformProperties,
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionProperties versionProperties) {
        this.platformProperties = platformProperties;
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.versionProperties = versionProperties;
    }

    /** 应用就绪后扫描平台工作区。 */
    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void check() {
        if (!versionProperties.isStartupRecoveryCheckEnabled()) {
            return;
        }
        List<WorkspaceConfiguration> workspaces = workspaceRepository
                .findByPlatformIdOrderByIdDesc(platformProperties.getPlatformId());
        for (WorkspaceConfiguration workspace : workspaces) {
            inspect(workspace);
        }
    }

    private void inspect(WorkspaceConfiguration workspace) {
        if (workspace.isArchived() || !hasCheckpoint(workspace)) {
            return;
        }
        Path root = workspaceRoot(workspace);
        if (root == null) {
            return;
        }
        try {
            if (hasRegularFile(root)) {
                return;
            }
        } catch (IOException exception) {
            LOG.error("workspace recovery startup check failed workspaceId={}",
                    workspace.getId(), exception);
            return;
        }
        if (workspace.getStatus() != WorkspaceStatus.RECOVERING) {
            workspace.updateStatus(WorkspaceStatus.RECOVERING);
            workspaceRepository.saveAndFlush(workspace);
        }
        LOG.warn("workspace requires recovery workspaceId={}", workspace.getId());
    }

    private boolean hasCheckpoint(WorkspaceConfiguration workspace) {
        String platformId = platformProperties.getPlatformId();
        return directoryCatalog.managedScopeNames().stream().anyMatch(scope -> !versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
                        platformId, workspace.getId(), scope, WorkspaceVersionKind.CHECKPOINT)
                .isEmpty());
    }

    private Path workspaceRoot(WorkspaceConfiguration workspace) {
        try {
            Path platformRoot = Path.of(platformProperties.getRootDirectory())
                    .toAbsolutePath().normalize();
            Path workspaceRoot = Path.of(workspace.getPath()).toAbsolutePath().normalize();
            if (workspaceRoot.equals(platformRoot) || !workspaceRoot.startsWith(platformRoot)) {
                LOG.error("workspace recovery path is outside platform root workspaceId={}",
                        workspace.getId());
                return null;
            }
            return workspaceRoot;
        } catch (RuntimeException exception) {
            LOG.error("workspace recovery path is invalid workspaceId={}", workspace.getId(), exception);
            return null;
        }
    }

    private boolean hasRegularFile(Path root) throws IOException {
        if (!Files.exists(root) || !Files.isDirectory(root) || Files.isSymbolicLink(root)) {
            return false;
        }
        try (var entries = Files.walk(root)) {
            return entries.filter(path -> !path.equals(root)).anyMatch(Files::isRegularFile);
        }
    }
}
