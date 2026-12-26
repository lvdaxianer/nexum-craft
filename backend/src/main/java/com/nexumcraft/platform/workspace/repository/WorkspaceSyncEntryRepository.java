package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区同步 outbox 持久化接口。 */
public interface WorkspaceSyncEntryRepository extends JpaRepository<WorkspaceSyncEntry, Long> {
    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    List<WorkspaceSyncEntry> findTop100ByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, WorkspaceSyncStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, WorkspaceSyncStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceIdAndStatusAndUpdatedAtBeforeOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, WorkspaceSyncStatus status,
            java.time.Instant cutoff, Pageable pageable);

    boolean existsByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
            String platformId, UUID workspaceId, String scopeDir, List<WorkspaceSyncStatus> statuses);

    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, WorkspaceSyncStatus status);

    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, String scopeDir, WorkspaceSyncStatus status);

    List<WorkspaceSyncEntry> findByPlatformIdAndWorkspaceIdAndScopeDirOrderByUpdatedAtDesc(
            String platformId, UUID workspaceId, String scopeDir);
}
