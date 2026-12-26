package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 工作区版本持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public interface WorkspaceVersionRepository extends JpaRepository<WorkspaceVersion, UUID> {
    List<WorkspaceVersion> findByPlatformIdAndWorkspaceId(String platformId, UUID workspaceId);

    /**
     * 按平台、工作区和受管目录倒序查询版本。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @return 版本列表
     */
    List<WorkspaceVersion> findByPlatformIdAndWorkspaceIdAndScopeDirOrderByVersionNoDesc(
            String platformId, UUID workspaceId, String scopeDir);

    List<WorkspaceVersion> findByPlatformIdAndWorkspaceIdAndScopeDirAndKindOrderByCreatedAtDesc(
            String platformId, UUID workspaceId, String scopeDir, WorkspaceVersionKind kind);

    Optional<WorkspaceVersion> findByPlatformIdAndWorkspaceIdAndId(
            String platformId, UUID workspaceId, UUID id);

    List<WorkspaceVersion> findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
            String platformId, UUID workspaceId, String scopeDir, List<WorkspaceVersionKind> kinds);
}
