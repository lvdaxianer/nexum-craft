package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 工作区版本持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public interface WorkspaceVersionRepository extends JpaRepository<WorkspaceVersion, UUID> {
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

    /**
     * 按平台、工作区、受管目录和可见类型分页倒序查询版本。
     *
     * @param platformId 平台标识
     * @param workspaceId 工作区标识
     * @param scopeDir 受管目录
     * @param kinds 可见版本类型
     * @param pageable 分页参数
     * @return 版本分页结果
     */
    Page<WorkspaceVersion> findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
            String platformId, UUID workspaceId, String scopeDir, List<WorkspaceVersionKind> kinds,
            Pageable pageable);
}
