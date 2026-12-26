package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.nio.file.Path;
import java.util.regex.Pattern;

/** 统一解析并校验平台项目与工作区的物理路径边界。 */
public final class WorkspacePathBoundary {
    private static final Pattern SAFE_IDENTIFIER = Pattern.compile("[A-Za-z0-9_-]+");

    private final Path platformRoot;

    public WorkspacePathBoundary(String platformRoot) {
        if (platformRoot == null || platformRoot.isBlank()) {
            throw new WorkspaceException(ApiErrorCode.ROOT_INVALID);
        }
        this.platformRoot = Path.of(platformRoot).toAbsolutePath().normalize();
    }

    public Path root() {
        return platformRoot;
    }

    public Path projectDirectory(String projectId) {
        return resolveIdentifier(projectId);
    }

    public Path workspaceDirectory(String projectId, String workspaceId) {
        return resolveIdentifier(projectId).resolve(safeIdentifier(workspaceId)).normalize();
    }

    /** 返回独立会话的受控工作区目录。 */
    public Path sessionDirectory(String sessionId) {
        return platformRoot.resolve("_sessions").resolve(safeIdentifier(sessionId)).normalize();
    }

    public Path referencesDirectory(String projectId, String workspaceId) {
        return workspaceDirectory(projectId, workspaceId).resolve("references").normalize();
    }

    public Path gitDirectory(String projectId, String workspaceId) {
        return workspaceDirectory(projectId, workspaceId).resolve("git").normalize();
    }

    public Path artifactsDirectory(String projectId, String workspaceId) {
        return workspaceDirectory(projectId, workspaceId).resolve("artifacts").normalize();
    }

    /**
     * 返回非受管辅助目录。
     *
     * @param projectId 项目标识
     * @param workspaceId 工作区标识
     * @return other 目录
     */
    public Path otherDirectory(String projectId, String workspaceId) {
        return workspaceDirectory(projectId, workspaceId).resolve("other").normalize();
    }

    /** 返回工作区私有运行时目录；该目录不属于源码文件视图。 */
    public Path runtimeDirectory(String projectId, String workspaceId) {
        return workspaceDirectory(projectId, workspaceId).resolve(".nexum-runtime").normalize();
    }

    private Path resolveIdentifier(String identifier) {
        return platformRoot.resolve(safeIdentifier(identifier)).normalize();
    }

    private String safeIdentifier(String identifier) {
        if (identifier == null || !SAFE_IDENTIFIER.matcher(identifier).matches()) {
            throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        return identifier;
    }
}
