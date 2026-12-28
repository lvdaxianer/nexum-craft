package com.nexumcraft.platform.workspace.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersion;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionDraft;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionFile;
import com.nexumcraft.platform.workspace.domain.WorkspaceVersionKind;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.repository.WorkspaceBlobObjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionFileRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceVersionRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionCreateRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionDetailResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionFileResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionListResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceVersionSummaryResponse;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.HexFormat;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 工作区 baseline/manual 版本生命周期服务。 */
@Service
public class WorkspaceVersionLifecycleService {
    private static final String SYSTEM_ACTOR = "system-versioning";
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();
    private static final List<WorkspaceVersionKind> USER_VISIBLE_KINDS = List.of(
            WorkspaceVersionKind.BASELINE, WorkspaceVersionKind.MANUAL);

    private final PlatformProperties platformProperties;
    private final WorkspaceAccessPolicy accessPolicy;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceVersionRepository versionRepository;
    private final WorkspaceVersionFileRepository fileRepository;
    private final WorkspaceBlobObjectRepository blobRepository;
    private final WorkspaceManifestBuilder manifestBuilder;
    private final WorkspaceVersionManifestStore manifestStore;
    private final WorkspaceBlobStore blobStore;
    private final WorkspaceVersionProperties properties;

    /** 创建版本生命周期服务。 */
    public WorkspaceVersionLifecycleService(
            PlatformProperties platformProperties,
            WorkspaceAccessPolicy accessPolicy,
            WorkspaceRepository workspaceRepository,
            WorkspaceVersionRepository versionRepository,
            WorkspaceVersionFileRepository fileRepository,
            WorkspaceBlobObjectRepository blobRepository,
            WorkspaceManifestBuilder manifestBuilder,
            WorkspaceVersionManifestStore manifestStore,
            WorkspaceBlobStore blobStore,
            WorkspaceVersionProperties properties) {
        this.platformProperties = platformProperties;
        this.accessPolicy = accessPolicy;
        this.workspaceRepository = workspaceRepository;
        this.versionRepository = versionRepository;
        this.fileRepository = fileRepository;
        this.blobRepository = blobRepository;
        this.manifestBuilder = manifestBuilder;
        this.manifestStore = manifestStore;
        this.blobStore = blobStore;
        this.properties = properties;
    }

    /** 生成手动版本；内容无变化或达到上限时返回稳定业务错误。 */
    @Transactional(noRollbackFor = WorkspaceNoChangesException.class)
    public WorkspaceVersionSummaryResponse create(
            AuthenticatedUser actor, UUID workspaceId, WorkspaceVersionCreateRequest request) {
        WorkspaceConfiguration workspace = requireWorkspace(actor, workspaceId);
        String scope = validateScope(request.scopeDir());
        Path scopeRoot = scopeRoot(workspace, scope);
        WorkspaceManifestSnapshot snapshot = manifestBuilder.build(scopeRoot);
        lockWorkspace(workspaceId);
        ensureBaseline(workspace, scope, snapshot);
        List<WorkspaceVersion> versions = visibleVersions(workspaceId, scope);
        if (sameAsLatest(versions, snapshot)) {
            throw new WorkspaceNoChangesException(
                    java.util.Map.of("scopeDir", scope));
        }
        versions = ensureCapacity(scope, versions);
        int nextVersion = nextVersion(versions);
        String createdBy = actor == null || actor.username() == null
                ? SYSTEM_ACTOR : actor.username();
        WorkspaceVersionDraft draft = new WorkspaceVersionDraft(
                workspaceId, scope, WorkspaceVersionKind.MANUAL, nextVersion,
                normalizeLabel(request.label()), snapshot.manifestHash(), snapshot.files().size(),
                snapshot.totalBytes(), createdBy);
        uploadBlobs(scopeRoot, snapshot);
        return WorkspaceVersionSummaryResponse.from(manifestStore.save(platformId(), draft, snapshot));
    }

    /** 查询当前平台工作区的 baseline/manual 版本。 */
    @Transactional(readOnly = true)
    public WorkspaceVersionListResponse list(UUID workspaceId, String scopeDir, int page, int size) {
        requireWorkspace(workspaceId);
        String scope = validateScope(scopeDir);
        PageRequest pageable = PageRequest.of(page, size);
        List<WorkspaceVersion> versions = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        platformId(), workspaceId, scope, USER_VISIBLE_KINDS);
        int from = Math.min(page * size, versions.size());
        int to = Math.min(from + size, versions.size());
        List<WorkspaceVersionSummaryResponse> items = versions.subList(from, to).stream()
                .map(WorkspaceVersionSummaryResponse::from).toList();
        int totalPages = (int) Math.ceil((double) versions.size() / size);
        return new WorkspaceVersionListResponse(items, pageable.getPageNumber(), size,
                versions.size(), totalPages);
    }

    /** 按当前主体查询工作区版本。 */
    @Transactional(readOnly = true)
    public WorkspaceVersionListResponse list(
            AuthenticatedUser actor, UUID workspaceId, String scopeDir, int page, int size) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return list(workspaceId, scopeDir, page, size);
    }

    /** 查询指定版本及分页 manifest。 */
    @Transactional(readOnly = true)
    public WorkspaceVersionDetailResponse detail(UUID workspaceId, UUID versionId, int page, int size) {
        requireWorkspace(workspaceId);
        WorkspaceVersion version = findVisibleVersion(workspaceId, versionId);
        Page<WorkspaceVersionFile> files = fileRepository.findByVersionId(versionId,
                PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "path")));
        Map<String, WorkspaceBlobObject> blobs = files.isEmpty() ? Map.of() : blobRepository
                .findByPlatformIdAndHashIn(platformId(), files.getContent().stream()
                        .map(WorkspaceVersionFile::getBlobHash).distinct().toList()).stream()
                .collect(Collectors.toMap(WorkspaceBlobObject::getHash, Function.identity()));
        return new WorkspaceVersionDetailResponse(
                WorkspaceVersionSummaryResponse.from(version),
                files.getContent().stream().map(file -> WorkspaceVersionFileResponse.from(file,
                        blobs.containsKey(file.getBlobHash()))).toList(),
                page, size, files.getTotalElements(), files.getTotalPages());
    }

    /** 按当前主体查询版本详情。 */
    @Transactional(readOnly = true)
    public WorkspaceVersionDetailResponse detail(
            AuthenticatedUser actor, UUID workspaceId, UUID versionId, int page, int size) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        return detail(workspaceId, versionId, page, size);
    }

    /** 删除 manual 版本并释放其 manifest 引用。 */
    @Transactional
    public void delete(UUID workspaceId, UUID versionId) {
        requireWorkspace(workspaceId);
        WorkspaceVersion version = findVisibleVersion(workspaceId, versionId);
        if (version.getKind() != WorkspaceVersionKind.MANUAL) {
            throw new WorkspaceException(ApiErrorCode.BASELINE_IMMUTABLE);
        }
        manifestStore.release(platformId(), version);
        versionRepository.flush();
    }

    /** 按当前主体删除工作区版本。 */
    @Transactional
    public void delete(AuthenticatedUser actor, UUID workspaceId, UUID versionId) {
        accessPolicy.requireActiveWorkspace(actor, workspaceId);
        delete(workspaceId, versionId);
    }

    private WorkspaceConfiguration requireWorkspace(UUID workspaceId) {
        return accessPolicy.requireActiveWorkspace(workspaceId);
    }

    private WorkspaceConfiguration requireWorkspace(AuthenticatedUser actor, UUID workspaceId) {
        return actor == null
                ? accessPolicy.requireActiveWorkspace(workspaceId)
                : accessPolicy.requireActiveWorkspace(actor, workspaceId);
    }

    private void lockWorkspace(UUID workspaceId) {
        workspaceRepository.findByPlatformIdAndIdForUpdate(platformId(), workspaceId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private void ensureBaseline(WorkspaceConfiguration workspace, String scope,
            WorkspaceManifestSnapshot snapshot) {
        List<WorkspaceVersion> baselines = versionRepository
                .findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                        platformId(), workspace.getId(), scope, List.of(WorkspaceVersionKind.BASELINE));
        if (baselines.isEmpty()) {
            WorkspaceVersionDraft draft = new WorkspaceVersionDraft(
                    workspace.getId(), scope, WorkspaceVersionKind.BASELINE, 1, "基线",
                    snapshot.manifestHash(), snapshot.files().size(), snapshot.totalBytes(), SYSTEM_ACTOR);
            uploadBlobs(scopeRoot(workspace, scope), snapshot);
            manifestStore.save(platformId(), draft, snapshot);
        }
    }

    private List<WorkspaceVersion> visibleVersions(UUID workspaceId, String scope) {
        return versionRepository.findByPlatformIdAndWorkspaceIdAndScopeDirAndKindInOrderByVersionNoDesc(
                platformId(), workspaceId, scope, USER_VISIBLE_KINDS);
    }

    private boolean sameAsLatest(List<WorkspaceVersion> versions, WorkspaceManifestSnapshot snapshot) {
        return !versions.isEmpty() && versions.get(0).getManifestHash().equals(snapshot.manifestHash());
    }

    private List<WorkspaceVersion> ensureCapacity(String scope, List<WorkspaceVersion> versions) {
        if (versions.size() >= properties.getMaxCount()) {
            if ("auto-rotate".equals(properties.getOnLimit())) {
                WorkspaceVersion oldestManual = versions.stream()
                        .filter(version -> version.getKind() == WorkspaceVersionKind.MANUAL)
                        .min(java.util.Comparator.comparing(WorkspaceVersion::getVersionNo))
                        .orElse(null);
                if (oldestManual != null) {
                    manifestStore.release(platformId(), oldestManual);
                    return visibleVersions(oldestManual.getWorkspaceId(), oldestManual.getScopeDir());
                }
            }
            throw new WorkspaceException(ApiErrorCode.VERSION_LIMIT_REACHED,
                    java.util.Map.of("scopeDir", scope, "maxCount", properties.getMaxCount(),
                            "versionNos", versions.stream().map(WorkspaceVersion::getVersionNo).toList()));
        }
        return versions;
    }

    private int nextVersion(List<WorkspaceVersion> versions) {
        return versions.stream().map(WorkspaceVersion::getVersionNo)
                .filter(java.util.Objects::nonNull).max(Integer::compareTo).orElse(0) + 1;
    }

    private String validateScope(String scopeDir) {
        if (!directoryCatalog.isManagedScope(scopeDir)) {
            throw new WorkspaceException(ApiErrorCode.VALIDATION_ERROR,
                    java.util.Map.of("field", "scopeDir"));
        }
        return scopeDir;
    }

    private Path scopeRoot(WorkspaceConfiguration workspace, String scope) {
        return Path.of(workspace.getPath()).toAbsolutePath().normalize().resolve(scope).normalize();
    }

    private WorkspaceVersion findVersion(UUID workspaceId, UUID versionId) {
        return versionRepository.findByPlatformIdAndWorkspaceIdAndId(platformId(), workspaceId, versionId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private WorkspaceVersion findVisibleVersion(UUID workspaceId, UUID versionId) {
        WorkspaceVersion version = findVersion(workspaceId, versionId);
        if (!USER_VISIBLE_KINDS.contains(version.getKind())) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return version;
    }

    private String normalizeLabel(String label) {
        return label == null || label.isBlank() ? null : label.trim();
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }

    private void uploadBlobs(Path scopeRoot, WorkspaceManifestSnapshot snapshot) {
        for (WorkspaceManifestFile file : snapshot.files()) {
            Path path = scopeRoot.resolve(file.path()).normalize();
            if (!path.startsWith(scopeRoot) || !Files.isRegularFile(path)) {
                throw new WorkspaceBlobStorageException();
            }
            if (!file.hash().equals(hash(path)) || size(path) != file.sizeBytes()) {
                throw new WorkspaceBlobStorageException();
            }
            try (InputStream input = Files.newInputStream(path)) {
                blobStore.store(platformId(), file.hash(), input, file.sizeBytes(), contentType(path));
            } catch (IOException exception) {
                throw new WorkspaceBlobStorageException(exception);
            }
        }
    }

    private String hash(Path path) {
        try (InputStream input = Files.newInputStream(path)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) != -1) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }

    private String contentType(Path path) {
        try {
            String detected = Files.probeContentType(path);
            return detected == null ? "application/octet-stream" : detected;
        } catch (IOException exception) {
            return "application/octet-stream";
        }
    }

    private long size(Path path) {
        try {
            return Files.size(path);
        } catch (IOException exception) {
            throw new WorkspaceBlobStorageException(exception);
        }
    }
}
