package com.nexumcraft.platform.workspace.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.domain.WorkspaceSnapshot;
import com.nexumcraft.platform.workspace.domain.WorkspaceTask;
import com.nexumcraft.platform.workspace.domain.WorkspaceTaskStatus;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository;
import com.nexumcraft.platform.workspace.web.WorkspaceCloneRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceBranchResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceCardResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceRenameRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceResponse;
import com.nexumcraft.platform.workspace.web.WorkspaceSnapshotRequest;
import com.nexumcraft.platform.workspace.web.WorkspaceSnapshotResponse;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.Map;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import com.nexumcraft.platform.common.api.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 工作区、初始化任务和快照管理服务。 */
@Service
public class WorkspaceManagementService {
    private static final String INITIALIZE_TASK_KEY = "workspace-initialize";
    private static final String CREATED = "WORKSPACE_CREATED";
    private static final String CLONED = "WORKSPACE_CLONED";
    private static final String RENAMED = "WORKSPACE_RENAMED";
    private static final String DELETED = "WORKSPACE_DELETED";
    private static final String SNAPSHOT_CREATED = "WORKSPACE_SNAPSHOT_CREATED";
    private static final String SNAPSHOT_RESTORED = "WORKSPACE_SNAPSHOT_RESTORED";

    private final PlatformProperties platformProperties;
    private final ProjectRepository projectRepository;
    private final WorkspaceRepository workspaceRepository;
    private final WorkspaceTaskRepository taskRepository;
    private final WorkspaceSnapshotRepository snapshotRepository;
    private final WorkspaceAuditService auditService;
    private final WorkspaceAccessPolicy accessPolicy;
    private final GitBranchService gitBranchService;
    private final WorkspaceDirectoryCatalog directoryCatalog = new WorkspaceDirectoryCatalog();

    public WorkspaceManagementService(
            PlatformProperties platformProperties,
            ProjectRepository projectRepository,
            WorkspaceRepository workspaceRepository,
            WorkspaceTaskRepository taskRepository,
            WorkspaceSnapshotRepository snapshotRepository,
            WorkspaceAuditService auditService,
            WorkspaceAccessPolicy accessPolicy,
            GitBranchService gitBranchService) {
        this.platformProperties = platformProperties;
        this.projectRepository = projectRepository;
        this.workspaceRepository = workspaceRepository;
        this.taskRepository = taskRepository;
        this.snapshotRepository = snapshotRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.gitBranchService = gitBranchService;
    }

    /**
     * 分页查询当前操作者可见的工作区卡片。
     *
     * @param actor 当前操作者
     * @param projectId 可选项目筛选条件
     * @param page 页码，从 1 开始
     * @param pageSize 每页数量
     * @return 工作区卡片分页响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    @Transactional(readOnly = true)
    public PageResponse<WorkspaceCardResponse> list(
            AuthenticatedUser actor, UUID projectId, int page, int pageSize) {
        int safePage = Math.max(1, page);
        int safePageSize = Math.min(Math.max(1, pageSize), 100);
        Pageable pageable = PageRequest.of(
                safePage - 1, safePageSize, Sort.by(Sort.Direction.DESC, "id"));
        Page<WorkspaceConfiguration> workspaces = visibleWorkspaces(actor, projectId, pageable);
        if (workspaces.isEmpty()) {
            return PageResponse.of(List.of(), safePage, safePageSize, workspaces.getTotalElements());
        }

        Map<UUID, ProjectConfiguration> projects = loadProjects(workspaces.getContent());
        List<WorkspaceCardResponse> cards = workspaces.getContent().stream()
                .map(workspace -> WorkspaceCardResponse.from(workspace, projectName(projects, workspace)))
                .toList();
        return PageResponse.of(cards, safePage, safePageSize, workspaces.getTotalElements());
    }

    @Transactional(readOnly = true)
    public WorkspaceResponse get(AuthenticatedUser actor, UUID id) {
        return toResponse(findWorkspace(actor, id));
    }

    /**
     * 修改工作区名称并记录审计事件。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @param request 重命名请求
     * @return 修改后的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @Transactional
    public WorkspaceResponse rename(AuthenticatedUser actor, UUID id, WorkspaceRenameRequest request) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, id);
        workspaceRepository.findByPlatformIdAndProjectIdForUpdate(platformId(), workspace.getProjectId());
        String name = request.name().trim();
        ensureUniqueName(workspace.getProjectId(), name, id);
        workspace.rename(name);
        WorkspaceConfiguration saved = workspaceRepository.saveAndFlush(workspace);
        auditService.record(actor, RENAMED, id, "projectId=" + saved.getProjectId());
        return toResponse(saved);
    }

    /**
     * 查询 Git 工作区的远程分支，并在 Git 尚未准备好时返回当前分支降级结果。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @return 分支列表及可用性提示
     * @author lvdaxianer@yeah.net
     * @date 2026-12-13
     */
    @Transactional(readOnly = true)
    public WorkspaceBranchResponse branches(AuthenticatedUser actor, UUID id) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, id);
        ProjectConfiguration project = accessPolicy.requireActiveProject(actor, workspace.getProjectId());
        if (project.getType() != com.nexumcraft.platform.project.domain.ProjectType.GIT) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_GIT_ONLY);
        }
        Path gitRoot = new WorkspacePathBoundary(platformRoot().ensureUsable().toString())
                .gitDirectory(project.getId().toString(), workspace.getId().toString());
        GitBranchService.Result result = gitBranchService.list(gitRoot, workspace.getBranch());
        return new WorkspaceBranchResponse(result.branches(), result.currentBranch(), result.available(), result.warning());
    }

    @Transactional
    public WorkspaceResponse create(AuthenticatedUser actor, WorkspaceRequest request) {
        platformRoot().ensureUsable();
        ProjectConfiguration project = accessPolicy.requireActiveProject(actor, request.projectId());
        String name = request.name().trim();
        ensureUniqueName(request.projectId(), name);
        WorkspaceConfiguration workspace = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                platformId(), project.getId(), name, project.getType(), branch(project, request.branch()),
                "", request.tags()));
        Path path = workspacePath(workspace);
        workspace.assignPath(path.toString());
        workspaceRepository.saveAndFlush(workspace);
        createWorkspaceLayout(path, project.getType());
        WorkspaceTask task = taskRepository.saveAndFlush(new WorkspaceTask(
                platformId(), workspace.getId(), INITIALIZE_TASK_KEY, "初始化工作区"));
        auditService.record(actor, CREATED, workspace.getId(), "projectId=" + project.getId());
        return WorkspaceResponse.from(workspace, project.getName(), task);
    }

    @Transactional
    public WorkspaceResponse clone(AuthenticatedUser actor, UUID id, WorkspaceCloneRequest request) {
        platformRoot().ensureUsable();
        WorkspaceConfiguration source = accessPolicy.requireActiveWorkspace(actor, id);
        ProjectConfiguration project = accessPolicy.requireActiveProject(actor, source.getProjectId());
        String name = request.name().trim();
        ensureUniqueName(project.getId(), name);
        boolean hasGitSource = hasGitSource(project);
        String targetBranch = branch(project, request.branch());
        if (hasGitSource) {
            Path sourceGitRoot = new WorkspacePathBoundary(platformRoot().ensureUsable().toString())
                    .gitDirectory(project.getId().toString(), source.getId().toString());
            if (Files.isDirectory(sourceGitRoot)
                    && !gitBranchService.isAvailable(sourceGitRoot, targetBranch, source.getBranch())) {
                throw new WorkspaceException(ApiErrorCode.WORKSPACE_BRANCH_INVALID);
            }
        }
        WorkspaceConfiguration copy = workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                platformId(), project.getId(), name, source.getType(), targetBranch,
                "", source.getTags()));
        Path targetPath = workspacePath(copy);
        copy.assignPath(targetPath.toString());
        workspaceRepository.saveAndFlush(copy);
        createWorkspaceLayout(targetPath, copy.getType());
        if (hasGitSource) {
            copyGitWorkspaceResources(Path.of(source.getPath()), targetPath);
        } else {
            copyDirectory(Path.of(source.getPath()), targetPath);
        }
        WorkspaceTask task = taskRepository.saveAndFlush(new WorkspaceTask(
                platformId(), copy.getId(), INITIALIZE_TASK_KEY, "初始化克隆工作区"));
        auditService.record(actor, CLONED, copy.getId(), "sourceWorkspaceId=" + id);
        return WorkspaceResponse.from(copy, project.getName(), task);
    }

    @Transactional
    public void delete(AuthenticatedUser actor, UUID id) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, id);
        snapshotRepository.deleteAll(snapshotRepository.findByPlatformIdAndWorkspaceId(platformId(), id));
        taskRepository.deleteAll(taskRepository.findByPlatformIdAndWorkspaceId(platformId(), id));
        deleteDirectory(Path.of(workspace.getPath()));
        deleteDirectory(snapshotRoot(id));
        workspaceRepository.delete(workspace);
        auditService.record(actor, DELETED, id, "projectId=" + workspace.getProjectId());
    }

    @Transactional
    public WorkspaceResponse cancelTask(AuthenticatedUser actor, UUID workspaceId, UUID taskId) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceTask task = findTask(workspaceId, taskId);
        if (task.getStatus() != WorkspaceTaskStatus.QUEUED
                && task.getStatus() != WorkspaceTaskStatus.PROCESSING) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_TASK_INVALID, java.util.Map.of("reason", "任务当前不可取消"));
        }
        task.cancel();
        return toResponse(workspace, taskRepository.saveAndFlush(task));
    }

    @Transactional
    public WorkspaceResponse retryTask(AuthenticatedUser actor, UUID workspaceId, UUID taskId) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceTask task = findTask(workspaceId, taskId);
        if (task.getStatus() != WorkspaceTaskStatus.FAILED
                && task.getStatus() != WorkspaceTaskStatus.CANCELLED) {
            throw new WorkspaceException(ApiErrorCode.WORKSPACE_TASK_INVALID, java.util.Map.of("reason", "任务当前不可重试"));
        }
        task.retry();
        return toResponse(workspace, taskRepository.saveAndFlush(task));
    }

    @Transactional(readOnly = true)
    public List<WorkspaceSnapshotResponse> listSnapshots(AuthenticatedUser actor, UUID workspaceId) {
        findWorkspace(actor, workspaceId);
        return snapshotRepository.findTop100ByPlatformIdAndWorkspaceIdOrderByIdDesc(
                        platformId(), workspaceId)
                .stream().map(WorkspaceSnapshotResponse::from).toList();
    }

    /**
     * 归档工作区。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @return 归档后的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Transactional
    public WorkspaceResponse archive(AuthenticatedUser actor, UUID id) {
        WorkspaceConfiguration workspace = findWorkspace(actor, id);
        accessPolicy.requireActiveProject(actor, workspace.getProjectId());
        workspace.archive();
        WorkspaceConfiguration saved = workspaceRepository.saveAndFlush(workspace);
        auditService.record(actor, "WORKSPACE_ARCHIVED", id, "projectId=" + workspace.getProjectId());
        return toResponse(saved);
    }

    /**
     * 恢复工作区。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @return 恢复后的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    @Transactional
    public WorkspaceResponse restore(AuthenticatedUser actor, UUID id) {
        WorkspaceConfiguration workspace = findWorkspace(actor, id);
        accessPolicy.requireActiveProject(actor, workspace.getProjectId());
        workspace.restore();
        WorkspaceConfiguration saved = workspaceRepository.saveAndFlush(workspace);
        auditService.record(actor, "WORKSPACE_RESTORED", id, "projectId=" + workspace.getProjectId());
        return toResponse(saved);
    }

    @Transactional
    public WorkspaceSnapshotResponse createSnapshot(
            AuthenticatedUser actor, UUID workspaceId, WorkspaceSnapshotRequest request) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        Path source = Path.of(workspace.getPath()).toAbsolutePath().normalize();
        Path snapshotPath = snapshotRoot(workspaceId).resolve("pending").normalize();
        createDirectory(snapshotPath);
        long size = copyDirectory(source, snapshotPath);
        WorkspaceSnapshot snapshot = snapshotRepository.saveAndFlush(new WorkspaceSnapshot(
                platformId(), workspaceId, request.name().trim(), "", size));
        Path finalPath = snapshotRoot(workspaceId).resolve(snapshot.getId().toString()).normalize();
        moveDirectory(snapshotPath, finalPath);
        snapshot.assignPath(finalPath.toString());
        WorkspaceSnapshot saved = snapshotRepository.saveAndFlush(snapshot);
        auditService.record(actor, SNAPSHOT_CREATED, workspaceId, "snapshotId=" + saved.getId());
        return WorkspaceSnapshotResponse.from(saved);
    }

    @Transactional
    public WorkspaceResponse restoreSnapshot(AuthenticatedUser actor, UUID workspaceId, UUID snapshotId) {
        WorkspaceConfiguration workspace = accessPolicy.requireActiveWorkspace(actor, workspaceId);
        WorkspaceSnapshot snapshot = snapshotRepository.findByPlatformIdAndWorkspaceIdAndId(
                        platformId(), workspaceId, snapshotId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
        clearDirectory(Path.of(workspace.getPath()));
        copyDirectory(Path.of(snapshot.getPath()), Path.of(workspace.getPath()));
        WorkspaceTask task = taskRepository.findByPlatformIdAndWorkspaceIdAndTaskKey(
                        platformId(), workspaceId, INITIALIZE_TASK_KEY).orElse(null);
        auditService.record(actor, SNAPSHOT_RESTORED, workspaceId, "snapshotId=" + snapshotId);
        return toResponse(workspace, task);
    }

    private WorkspaceResponse toResponse(WorkspaceConfiguration workspace) {
        WorkspaceTask task = taskRepository.findByPlatformIdAndWorkspaceIdAndTaskKey(
                platformId(), workspace.getId(), INITIALIZE_TASK_KEY).orElse(null);
        return toResponse(workspace, task);
    }

    /**
     * 按权限范围分页读取工作区。
     *
     * @param actor 当前操作者
     * @param projectId 可选项目筛选条件
     * @param pageable 分页和排序条件
     * @return 当前权限范围内的工作区分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private Page<WorkspaceConfiguration> visibleWorkspaces(
            AuthenticatedUser actor, UUID projectId, Pageable pageable) {
        if (actor.isPlatformAdmin()) {
            return projectId == null
                    ? workspaceRepository.findByPlatformId(platformId(), pageable)
                    : workspaceRepository.findByPlatformIdAndProjectId(platformId(), projectId, pageable);
        }
        return projectId == null
                ? workspaceRepository.findPageByPlatformIdAndProjectOwnerId(
                        platformId(), actor.id(), pageable)
                : workspaceRepository.findPageByPlatformIdAndProjectIdAndProjectOwnerId(
                        platformId(), projectId, actor.id(), pageable);
    }

    /**
     * 批量读取工作区关联项目并建立内存索引。
     *
     * @param workspaces 当前页工作区
     * @return 按项目 ID 索引的项目配置
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private Map<UUID, ProjectConfiguration> loadProjects(List<WorkspaceConfiguration> workspaces) {
        List<UUID> projectIds = workspaces.stream()
                .map(WorkspaceConfiguration::getProjectId)
                .distinct()
                .toList();
        return projectRepository.findByPlatformIdAndIdInAndDeletedFalse(platformId(), projectIds)
                .stream()
                .collect(Collectors.toMap(ProjectConfiguration::getId, Function.identity()));
    }

    /**
     * 从内存项目索引解析工作区所属项目名称。
     *
     * @param projects 项目索引
     * @param workspace 工作区配置
     * @return 项目名称
     * @author lvdaxianer@yeah.net
     * @date 2026-12-28
     */
    private String projectName(Map<UUID, ProjectConfiguration> projects, WorkspaceConfiguration workspace) {
        ProjectConfiguration project = projects.get(workspace.getProjectId());
        if (project == null) {
            throw new WorkspaceException(ApiErrorCode.NOT_FOUND);
        }
        return project.getName();
    }

    private WorkspaceResponse toResponse(WorkspaceConfiguration workspace, WorkspaceTask task) {
        ProjectConfiguration project = findProject(workspace.getProjectId());
        return WorkspaceResponse.from(workspace, project.getName(), task);
    }

    private ProjectConfiguration findProject(UUID id) {
        return projectRepository.findByPlatformIdAndIdAndDeletedFalse(platformId(), id)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private WorkspaceConfiguration findWorkspace(AuthenticatedUser actor, UUID id) {
        return accessPolicy.requireWorkspace(actor, id);
    }

    private WorkspaceTask findTask(UUID workspaceId, UUID taskId) {
        return taskRepository.findByPlatformIdAndWorkspaceIdAndId(platformId(), workspaceId, taskId)
                .orElseThrow(() -> new WorkspaceException(ApiErrorCode.NOT_FOUND));
    }

    private void ensureUniqueName(UUID projectId, String name) {
        if (workspaceRepository.existsByPlatformIdAndProjectIdAndNameIgnoreCase(platformId(), projectId, name)) {
            throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("field", "name"));
        }
    }

    private void ensureUniqueName(UUID projectId, String name, UUID excludedId) {
        if (workspaceRepository.existsByPlatformIdAndProjectIdAndNameIgnoreCaseAndIdNot(
                platformId(), projectId, name, excludedId)) {
            throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("field", "name"));
        }
    }

    private String branch(ProjectConfiguration project, String requestedBranch) {
        return hasGitSource(project)
                ? (requestedBranch == null || requestedBranch.isBlank() ? "main" : requestedBranch.trim())
                : "无 Git 分支";
    }

    /**
     * 判断项目是否具备可用于会话来源准备的 Git 地址。
     * @param project 项目配置
     * @return 存在 Git 类型且来源地址非空时返回 true
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    private boolean hasGitSource(ProjectConfiguration project) {
        return project.getType() == com.nexumcraft.platform.project.domain.ProjectType.GIT
                && project.getSource() != null && !project.getSource().isBlank();
    }

    private Path workspacePath(WorkspaceConfiguration workspace) {
        return new WorkspacePathBoundary(platformRoot().ensureUsable().toString())
                .workspaceDirectory(workspace.getProjectId().toString(), workspace.getId().toString());
    }

    private Path snapshotRoot(UUID workspaceId) {
        return platformRoot().ensureUsable().resolve("_platform").resolve("snapshots")
                .resolve(workspaceId.toString()).normalize();
    }

    private void createWorkspaceLayout(Path workspacePath, com.nexumcraft.platform.project.domain.ProjectType type) {
        createDirectory(workspacePath);
        Path references = workspacePath.resolve("references");
        createDirectory(references);
        for (String referenceSlot : List.of("raw", "prd", "openspec", "design", "api", "assets")) {
            createDirectory(references.resolve(referenceSlot));
        }
        createDirectory(workspacePath.resolve("artifacts"));
        directoryCatalog.find(WorkspaceDirectoryCatalog.OTHER)
                .ifPresent(definition -> createDirectory(workspacePath.resolve(definition.relativePath())));
        if (type == com.nexumcraft.platform.project.domain.ProjectType.GIT) {
            createDirectory(workspacePath.resolve(WorkspaceDirectoryCatalog.GIT));
        }
    }

    private void createDirectory(Path path) {
        ensureInsideRoot(path);
        try {
            Files.createDirectories(path);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private long copyDirectory(Path source, Path target) {
        ensureInsideRoot(source);
        ensureInsideRoot(target);
        try {
            Files.createDirectories(target);
            try (var paths = Files.walk(source)) {
                return paths.filter(path -> !path.equals(source)).map(path -> copyPath(source, target, path)).mapToLong(Long::longValue).sum();
            }
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void copyGitWorkspaceResources(Path source, Path target) {
        for (String relativePath : List.of("references", "artifacts", WorkspaceDirectoryCatalog.OTHER)) {
            Path sourcePath = source.resolve(relativePath);
            if (Files.exists(sourcePath)) copyDirectory(sourcePath, target.resolve(relativePath));
        }
    }

    private long copyPath(Path source, Path target, Path path) {
        try {
            Path destination = target.resolve(source.relativize(path)).normalize();
            if (Files.isDirectory(path)) {
                Files.createDirectories(destination);
                return 0L;
            }
            Files.createDirectories(destination.getParent());
            Files.copy(path, destination, StandardCopyOption.REPLACE_EXISTING);
            return Files.size(path);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void clearDirectory(Path path) {
        ensureInsideRoot(path);
        try (var paths = Files.list(path)) {
            paths.forEach(this::deleteDirectory);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void moveDirectory(Path source, Path target) {
        ensureInsideRoot(source);
        ensureInsideRoot(target);
        try {
            Files.createDirectories(target.getParent());
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void deleteDirectory(Path path) {
        ensureInsideRoot(path);
        if (!Files.exists(path)) return;
        try (var paths = Files.walk(path)) {
            paths.sorted(Comparator.reverseOrder()).forEach(item -> {
                try {
                    Files.deleteIfExists(item);
                } catch (IOException exception) {
                    throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
                }
            });
        } catch (IOException exception) {
            throw new WorkspaceException(ApiErrorCode.INTERNAL_ERROR);
        }
    }

    private void ensureInsideRoot(Path path) {
        Path root = platformRoot().ensureUsable();
        if (!path.toAbsolutePath().normalize().startsWith(root)) {
            throw new WorkspaceException(ApiErrorCode.CONFLICT, java.util.Map.of("reason", "工作区路径越界"));
        }
    }

    private PlatformRootService platformRoot() {
        return new PlatformRootService(platformProperties.getRootDirectory());
    }

    private String platformId() {
        return platformProperties.getPlatformId();
    }
}
