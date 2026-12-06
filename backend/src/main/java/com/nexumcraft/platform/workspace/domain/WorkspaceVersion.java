package com.nexumcraft.platform.workspace.domain;

import com.nexumcraft.platform.common.persistence.BasePlatformEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Convert;
import jakarta.persistence.Table;
import java.util.Set;
import java.util.UUID;

/**
 * 受管工作区目录的不可变版本元数据。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Entity
@Table(name = "workspace_versions")
public class WorkspaceVersion extends BasePlatformEntity {
    private static final Set<String> MANAGED_SCOPES = Set.of("references", "artifacts", "git");

    @Column(name = "workspace_id", nullable = false)
    private UUID workspaceId;

    @Column(name = "scope_dir", nullable = false, length = 64)
    private String scopeDir;

    @Convert(converter = WorkspaceVersionKindConverter.class)
    @Column(nullable = false, length = 16)
    private WorkspaceVersionKind kind;

    @Column(name = "version_no")
    private Integer versionNo;

    @Column(length = 128)
    private String label;

    @Column(name = "manifest_hash", nullable = false, length = 64)
    private String manifestHash;

    @Column(name = "file_count", nullable = false)
    private int fileCount;

    @Column(name = "total_bytes", nullable = false)
    private long totalBytes;

    @Column(name = "created_by", nullable = false, length = 128)
    private String createdBy;

    protected WorkspaceVersion() {
        super();
    }

    private WorkspaceVersion(String platformId, WorkspaceVersionDraft draft) {
        super(platformId);
        applyDraft(draft);
    }

    /**
     * 创建受平台范围保护的工作区版本。
     *
     * @param platformId 平台标识
     * @param draft 版本数据
     * @return 工作区版本
     */
    public static WorkspaceVersion create(String platformId, WorkspaceVersionDraft draft) {
        validatePlatform(platformId);
        return new WorkspaceVersion(platformId, draft);
    }

    /**
     * 返回工作区标识。
     *
     * @return 工作区标识
     */
    public UUID getWorkspaceId() {
        return workspaceId;
    }

    /**
     * 返回受管目录。
     *
     * @return 目录名称
     */
    public String getScopeDir() {
        return scopeDir;
    }

    /**
     * 返回版本类型。
     *
     * @return 版本类型
     */
    public WorkspaceVersionKind getKind() {
        return kind;
    }

    /**
     * 返回用户可见版本号。
     *
     * @return 版本号或 checkpoint 的空值
     */
    public Integer getVersionNo() {
        return versionNo;
    }

    /**
     * 返回版本说明。
     *
     * @return 版本说明
     */
    public String getLabel() {
        return label;
    }

    /**
     * 返回 manifest 摘要。
     *
     * @return manifest 摘要
     */
    public String getManifestHash() {
        return manifestHash;
    }

    /**
     * 返回版本文件数量。
     *
     * @return 文件数量
     */
    public int getFileCount() {
        return fileCount;
    }

    /**
     * 返回版本文件总大小。
     *
     * @return 文件总大小
     */
    public long getTotalBytes() {
        return totalBytes;
    }

    /**
     * 返回创建者。
     *
     * @return 创建者
     */
    public String getCreatedBy() {
        return createdBy;
    }

    private void applyDraft(WorkspaceVersionDraft draft) {
        if (draft == null) {
            throw new IllegalArgumentException("workspace version draft is required");
        }
        validateDraft(draft);
        workspaceId = draft.workspaceId();
        scopeDir = draft.scopeDir();
        kind = draft.kind();
        versionNo = draft.versionNo();
        label = draft.label();
        manifestHash = draft.manifestHash();
        fileCount = draft.fileCount();
        totalBytes = draft.totalBytes();
        createdBy = draft.createdBy();
    }

    private void validateDraft(WorkspaceVersionDraft draft) {
        if (draft.workspaceId() == null || !MANAGED_SCOPES.contains(draft.scopeDir())
                || draft.kind() == null || draft.manifestHash() == null
                || draft.manifestHash().isBlank() || draft.createdBy() == null
                || draft.createdBy().isBlank() || draft.fileCount() < 0 || draft.totalBytes() < 0) {
            throw new IllegalArgumentException("invalid workspace version draft");
        }
        validateVersionNumber(draft);
    }

    private void validateVersionNumber(WorkspaceVersionDraft draft) {
        boolean isCheckpoint = draft.kind() == WorkspaceVersionKind.CHECKPOINT;
        boolean hasPositiveNumber = draft.versionNo() != null && draft.versionNo() > 0;
        if (isCheckpoint != (draft.versionNo() == null) || !isCheckpoint && !hasPositiveNumber) {
            throw new IllegalArgumentException("invalid workspace version number");
        }
    }

    private static void validatePlatform(String platformId) {
        if (platformId == null || platformId.isBlank()) {
            throw new IllegalArgumentException("platform id is required");
        }
    }
}
