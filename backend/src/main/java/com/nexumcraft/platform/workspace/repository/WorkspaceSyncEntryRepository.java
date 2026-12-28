package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区同步 outbox 持久化接口。 */
public interface WorkspaceSyncEntryRepository extends JpaRepository<WorkspaceSyncEntry, Long> {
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

    /** 统计指定 scope 的待处理和上传中条目。 */
    long countByPlatformIdAndWorkspaceIdAndScopeDirAndStatusIn(
            String platformId, UUID workspaceId, String scopeDir,
            Collection<WorkspaceSyncStatus> statuses);

    /** 统计指定 scope 的目标状态条目。 */
    long countByPlatformIdAndWorkspaceIdAndScopeDirAndStatus(
            String platformId, UUID workspaceId, String scopeDir, WorkspaceSyncStatus status);

    /** 查询指定 scope 最近一次成功同步记录。 */
    Optional<WorkspaceSyncEntry>
            findTopByPlatformIdAndWorkspaceIdAndScopeDirAndStatusOrderByUpdatedAtDesc(
                    String platformId, UUID workspaceId, String scopeDir, WorkspaceSyncStatus status);
}
