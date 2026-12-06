package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFileId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 工作区版本 manifest 条目持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public interface WorkspaceVersionFileRepository
        extends JpaRepository<WorkspaceVersionFile, WorkspaceVersionFileId> {
    /**
     * 按虚拟路径顺序查询一个版本的 manifest。
     *
     * @param versionId 版本标识
     * @return manifest 条目
     */
    List<WorkspaceVersionFile> findByVersionIdOrderByPath(UUID versionId);

    Page<WorkspaceVersionFile> findByVersionId(UUID versionId, Pageable pageable);
}
