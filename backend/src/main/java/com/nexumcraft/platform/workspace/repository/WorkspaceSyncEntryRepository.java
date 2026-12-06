package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceSyncEntry;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncStatus;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区同步 outbox 持久化接口。 */
public interface WorkspaceSyncEntryRepository extends JpaRepository<WorkspaceSyncEntry, Long> {
    List<WorkspaceSyncEntry> findTop100ByPlatformIdAndWorkspaceIdAndStatusOrderByCreatedAtAsc(
            String platformId, UUID workspaceId, WorkspaceSyncStatus status);
}
