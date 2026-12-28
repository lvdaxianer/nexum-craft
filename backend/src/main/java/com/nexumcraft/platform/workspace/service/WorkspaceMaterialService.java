package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSyncOperation;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialUploadFileResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialRecord;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialUploadResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceMaterialUploadStatus;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.LinkOption;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Comparator;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

/** 工作区原始资料上传服务，统一写入 references/raw 并登记同步 outbox。 */
@Service
public class WorkspaceMaterialService {
    private static final int MAX_FILE_COUNT = 20;
    private static final String RAW_DIRECTORY = "references/raw";
    private static final String RAW_SCOPE_PATH = "references/raw/";
    private static final String UPLOAD_ACTION = "WORKSPACE_MATERIAL_UPLOAD";

    private final PlatformProperties platformProperties;
    private final WorkspaceVersionProperties versionProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceSyncService syncService;
    private final WorkspaceAuditService auditService;

    /**
     * 创建工作区资料上传服务。
     *
     * @param platformProperties 平台存储配置
     * @param versionProperties 工作区文件大小配置
     * @param accessPolicy 工作区访问策略
     * @param syncService 同步 outbox 服务
     * @param auditService 工作区审计服务
     */
    public WorkspaceMaterialService(
            PlatformProperties platformProperties,
            WorkspaceVersionProperties versionProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceSyncService syncService,
            WorkspaceAuditService auditService) {
        this.platformProperties = platformProperties;
        this.versionProperties = versionProperties;
        this.accessPolicy = accessPolicy;
        this.syncService = syncService;
        this.auditService = auditService;
    }

    /**
     * 批量上传资料；每个文件独立返回成功或失败结果。
     *
     * @param actor 当前操作者
     * @param workspaceId 工作区标识
     * @param files multipart 文件列表
     * @return 多文件上传结果
     */
    public WorkspaceMaterialUploadResponse upload(
            AuthenticatedUser actor, UUID workspaceId, List<MultipartFile> files) {
        validateBatch(files);
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path workspaceRoot = workspaceRoot(workspace);
        Path rawDirectory = rawDirectory(workspaceRoot);
        List<WorkspaceMaterialUploadFileResponse> results = files.stream()
                .map(file -> uploadOne(actor, workspaceId, workspaceRoot, rawDirectory, file))
                .toList();
        int uploadedCount = count(results, WorkspaceMaterialUploadStatus.UPLOADED);
        int failedCount = results.size() - uploadedCount;
        auditService.record(actor, UPLOAD_ACTION, workspaceId,
                "uploaded=" + uploadedCount + ",failed=" + failedCount);
        return new WorkspaceMaterialUploadResponse(results, uploadedCount, failedCount);
    }

    /**
     * 查询工作区已经落盘的原始资料，供抽屉重新打开或刷新后恢复展示。
     *
     * @param actor 当前操作者
     * @param workspaceId 工作区标识
     * @return references/raw 下的普通文件
     */
    public List<WorkspaceMaterialRecord> list(AuthenticatedUser actor, UUID workspaceId) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path rawDirectory = rawDirectory(workspaceRoot(workspace));
        int maxFiles = versionProperties.getMaxRawMaterialFiles();
        try (var paths = Files.list(rawDirectory)) {
            List<Path> files = paths.filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .limit((long) maxFiles + 1L)
                    .toList();
            if (files.size() > maxFiles) {
                throw new WorkspaceException(ApiErrorCode.WORKSPACE_MATERIAL_LIST_LIMIT,
                        Map.of("maxFiles", maxFiles));
            }
            return files.stream()
                    .sorted(Comparator.comparing(path -> path.getFileName().toString()))
                    .map(path -> materialRecord(path.getFileName().toString(), path))
                    .toList();
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private WorkspaceMaterialUploadFileResponse uploadOne(
            AuthenticatedUser actor, UUID workspaceId, Path workspaceRoot,
            Path rawDirectory, MultipartFile file) {
        String originalFilename = file == null ? "" : String.valueOf(file.getOriginalFilename());
        long size = file == null ? 0L : Math.max(file.getSize(), 0L);
        String filename;
        try {
            filename = safeFilename(file);
            validateSize(file);
        } catch (WorkspaceException exception) {
            return failed(originalFilename, size, exception.getErrorCode());
        }
        Path target = rawDirectory.resolve(filename).normalize();
        if (!target.startsWith(rawDirectory)) {
            return failed(filename, size, ApiErrorCode.PATH_OUT_OF_BOUND);
        }
        return writeAndEnqueue(actor, workspaceId, workspaceRoot, target, filename, size, file);
    }

    private WorkspaceMaterialUploadFileResponse writeAndEnqueue(
            AuthenticatedUser actor, UUID workspaceId, Path workspaceRoot, Path target,
            String filename, long size, MultipartFile file) {
        Path temporary = null;
        try {
            if (Files.exists(target, LinkOption.NOFOLLOW_LINKS)) {
                return failed(filename, size, ApiErrorCode.CONFLICT);
            }
            temporary = Files.createTempFile(target.getParent(), ".material-", ".tmp");
            file.transferTo(temporary);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
            return enqueueUploadedFile(workspaceId, workspaceRoot, target, filename, size);
        } catch (FileAlreadyExistsException exception) {
            return failed(filename, size, ApiErrorCode.CONFLICT);
        } catch (AtomicMoveNotSupportedException exception) {
            return failed(filename, size, ApiErrorCode.INTERNAL_ERROR);
        } catch (WorkspaceException exception) {
            return failed(filename, size, exception.getErrorCode());
        } catch (IOException exception) {
            return failed(filename, size, ApiErrorCode.INTERNAL_ERROR);
        } catch (RuntimeException exception) {
            return failed(filename, size, ApiErrorCode.INTERNAL_ERROR);
        } finally {
            deleteQuietly(temporary);
        }
    }

    private WorkspaceMaterialUploadFileResponse enqueueUploadedFile(
            UUID workspaceId, Path workspaceRoot, Path target,
            String filename, long size) {
        try {
            syncService.enqueueFileChange(
                    platformProperties.getPlatformId(), workspaceId, workspaceRoot,
                    RAW_SCOPE_PATH + filename, WorkspaceSyncOperation.UPSERT)
                    .orElseThrow(() -> new WorkspaceException(ApiErrorCode.INTERNAL_ERROR));
            return uploaded(filename, size);
        } catch (WorkspaceException exception) {
            deleteQuietly(target);
            return failed(filename, size, exception.getErrorCode());
        } catch (RuntimeException exception) {
            deleteQuietly(target);
            return failed(filename, size, ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void validateBatch(List<MultipartFile> files) {
        if (files == null || files.isEmpty() || files.size() > MAX_FILE_COUNT) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private void validateSize(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > versionProperties.getMaxBlobSize()) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
    }

    private String safeFilename(MultipartFile file) {
        if (file == null || file.getOriginalFilename() == null) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR);
        }
        String filename = file.getOriginalFilename().trim();
        if (filename.isBlank() || filename.equals(".") || filename.equals("..")
                || filename.length() > 128 || filename.indexOf('/') >= 0
                || filename.indexOf('\\') >= 0
                || filename.chars().anyMatch(Character::isISOControl)) {
            throw new WorkspaceException(filename.contains("/") || filename.contains("\\")
                    ? ApiErrorCode.PATH_OUT_OF_BOUND : ApiErrorCode.VALIDATION_ERROR);
        }
        return filename;
    }

    private Path workspaceRoot(WorkspaceConfiguration workspace) {
        Path root = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path platformRoot = new PlatformRootService(platformProperties.getRootDirectory()).ensureUsable();
        try {
            Path realPlatformRoot = platformRoot.toRealPath();
            Path realRoot = root.toRealPath();
            if (!realRoot.startsWith(realPlatformRoot) || !Files.isDirectory(realRoot)) {
                throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
            }
            return realRoot;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
    }

    private Path rawDirectory(Path workspaceRoot) {
        try {
            Path raw = Files.createDirectories(workspaceRoot.resolve(RAW_DIRECTORY)).toRealPath();
            if (!raw.startsWith(workspaceRoot)) {
                throw new WorkspaceException(ApiErrorCode.PATH_OUT_OF_BOUND);
            }
            return raw;
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private int count(List<WorkspaceMaterialUploadFileResponse> results,
            WorkspaceMaterialUploadStatus status) {
        return (int) results.stream().filter(result -> result.status() == status).count();
    }

    private WorkspaceMaterialUploadFileResponse uploaded(String filename, long size) {
        return new WorkspaceMaterialUploadFileResponse(
                filename, RAW_SCOPE_PATH + filename, size,
                WorkspaceMaterialUploadStatus.UPLOADED, null, null, false);
    }

    private WorkspaceMaterialRecord materialRecord(String filename, Path path) {
        try {
            return new WorkspaceMaterialRecord(filename, RAW_SCOPE_PATH + filename, Files.size(path));
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private WorkspaceMaterialUploadFileResponse failed(
            String filename, long size, ApiErrorCode errorCode) {
        return new WorkspaceMaterialUploadFileResponse(
                filename, null, size, WorkspaceMaterialUploadStatus.FAILED,
                errorCode.code(), errorCode.message(), errorCode == ApiErrorCode.INTERNAL_ERROR);
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // 临时文件清理失败由后续 workspace 恢复与同步检查发现，不覆盖原始上传结果。
        }
    }
}
