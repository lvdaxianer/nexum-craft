package com.nexumcraft.platform.workspace.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.workspace.service.CodingWorkspaceService;
import com.nexumcraft.platform.workspace.service.WorkspaceManagementService;
import com.nexumcraft.platform.workspace.service.WorkspaceMaterialService;
import com.nexumcraft.platform.workspace.service.WorkspaceTerminalService;
import com.nexumcraft.platform.workspace.service.WorkspaceSyncStatusService;
import com.nexumcraft.platform.workspace.service.WorkspaceVersionLifecycleService;
import com.nexumcraft.platform.workspace.service.WorkspaceVersionRestoreService;
import com.nexumcraft.platform.workspace.service.WorkspaceDiffService;
import com.nexumcraft.platform.workspace.service.WorkspaceRecoveryService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Max;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 工作区、任务和快照 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/workspaces")
public class WorkspaceController {
    private final WorkspaceManagementService service;
    private final CodingWorkspaceService codingService;
    private final WorkspaceTerminalService terminalService;
    private final WorkspaceSyncStatusService syncStatusService;
    private final WorkspaceVersionLifecycleService versionService;
    private final WorkspaceVersionRestoreService restoreService;
    private final WorkspaceDiffService diffService;
    private final WorkspaceRecoveryService recoveryService;
    private final WorkspaceMaterialService materialService;

    public WorkspaceController(
            WorkspaceManagementService service,
            CodingWorkspaceService codingService,
            WorkspaceTerminalService terminalService,
            WorkspaceSyncStatusService syncStatusService,
            WorkspaceVersionLifecycleService versionService,
            WorkspaceVersionRestoreService restoreService,
            WorkspaceDiffService diffService,
            WorkspaceRecoveryService recoveryService,
            WorkspaceMaterialService materialService) {
        this.service = service;
        this.codingService = codingService;
        this.terminalService = terminalService;
        this.syncStatusService = syncStatusService;
        this.versionService = versionService;
        this.restoreService = restoreService;
        this.diffService = diffService;
        this.recoveryService = recoveryService;
        this.materialService = materialService;
    }

    @PostMapping("/{id}/terminal/exec")
    public ApiResponse<TerminalExecResponse> terminalExec(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody TerminalExecRequest request) {
        return ApiResponse.success(terminalService.exec(actor, id, request));
    }

    @GetMapping("/{id}/coding")
    public ApiResponse<CodingWorkspaceResponse> coding(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(codingService.get(actor, id));
    }

    /**
     * 按文件标识读取工作区内单个文本文件正文。
     *
     * @param actor 当前主体
     * @param id 工作区标识
     * @param fileId 文件标识
     * @return 单个文件响应
     */
    @GetMapping("/{id}/files/{fileId}")
    public ApiResponse<CodingFileResponse> getFile(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable String fileId) {
        return ApiResponse.success(codingService.getFile(actor, id, fileId));
    }

    @PutMapping("/{id}/files/{fileId}")
    public ApiResponse<CodingFileResponse> saveFile(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable String fileId,
            @Valid @RequestBody CodingFileRequest request) {
        return ApiResponse.success(codingService.saveFile(actor, id, fileId, request));
    }

    /**
     * 删除工作区根目录内的文件或目录。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @param fileId 服务端返回的相对路径 ID
     * @return 删除结果
     * @author lvdaxianer@yeah.net
     * @date 2026-12-19
     */
    @DeleteMapping("/{id}/files/{fileId}")
    public ApiResponse<CodingFileDeleteResponse> deleteFile(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable String fileId) {
        return ApiResponse.success(codingService.deleteFile(actor, id, fileId));
    }

    @PostMapping("/{id}/terminal")
    public ApiResponse<List<CodingTerminalLineResponse>> terminal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody CodingTerminalRequest request) {
        return ApiResponse.success(codingService.runTerminal(actor, id, request));
    }

    @GetMapping
    public ApiResponse<PageResponse<WorkspaceCardResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(defaultValue = "1") @Positive int page,
            @RequestParam(defaultValue = "50") @Positive @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor, projectId, page, pageSize));
    }

    @GetMapping("/{id}")
    public ApiResponse<WorkspaceResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.get(actor, id));
    }

    /**
     * 修改工作区名称。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @param request 重命名请求
     * @return 修改后的工作区
     * @author lvdaxianer@yeah.net
     * @date 2026-12-14
     */
    @PatchMapping("/{id}/name")
    public ApiResponse<WorkspaceResponse> rename(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceRenameRequest request) {
        return ApiResponse.success(service.rename(actor, id, request));
    }

    /**
     * 查询 Git 工作区远程分支。
     *
     * @param actor 当前操作者
     * @param id 工作区标识
     * @return 远程分支列表及可用性提示
     */
    @GetMapping("/{id}/branches")
    public ApiResponse<WorkspaceBranchResponse> branches(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.branches(actor, id));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WorkspaceResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody WorkspaceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, request)));
    }

    @PostMapping("/{id}/clone")
    public ResponseEntity<ApiResponse<WorkspaceResponse>> clone(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceCloneRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.clone(actor, id, request)));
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
    @PostMapping("/{id}/archive")
    public ApiResponse<WorkspaceResponse> archive(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.archive(actor, id));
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
    @PostMapping("/{id}/restore")
    public ApiResponse<WorkspaceResponse> restore(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.restore(actor, id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{workspaceId}/tasks/{taskId}/cancel")
    public ApiResponse<WorkspaceResponse> cancelTask(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID taskId) {
        return ApiResponse.success(service.cancelTask(actor, workspaceId, taskId));
    }

    @PostMapping("/{workspaceId}/tasks/{taskId}/retry")
    public ApiResponse<WorkspaceResponse> retryTask(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID taskId) {
        return ApiResponse.success(service.retryTask(actor, workspaceId, taskId));
    }

    @GetMapping("/{id}/snapshots")
    public ApiResponse<List<WorkspaceSnapshotResponse>> listSnapshots(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(service.listSnapshots(actor, id));
    }

    @PostMapping("/{id}/snapshots")
    public ResponseEntity<ApiResponse<WorkspaceSnapshotResponse>> createSnapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceSnapshotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.createSnapshot(actor, id, request)));
    }

    @PostMapping("/{workspaceId}/snapshots/{snapshotId}/restore")
    public ApiResponse<WorkspaceResponse> restoreSnapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID snapshotId) {
        return ApiResponse.success(service.restoreSnapshot(actor, workspaceId, snapshotId));
    }

    /** 查询工作区 references/artifacts/git 的异步同步状态。 */
    @GetMapping("/{id}/sync-status")
    public ApiResponse<List<WorkspaceSyncStatusResponse>> syncStatus(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(syncStatusService.status(actor, id));
    }

    /** 重试指定受管目录的失败同步条目。 */
    @PostMapping("/{id}/sync-retry")
    public ApiResponse<WorkspaceSyncRetryResponse> syncRetry(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceSyncRetryRequest request) {
        return ApiResponse.success(syncStatusService.retry(actor, id, request.scopeDir()));
    }

    /** 生成 baseline/manual 工作区版本。 */
    @PostMapping("/{id}/versions")
    public ResponseEntity<ApiResponse<WorkspaceVersionSummaryResponse>> createVersion(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @RequestBody WorkspaceVersionCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(versionService.create(actor, id, request)));
    }

    /** 查询工作区可见版本列表。 */
    @GetMapping("/{id}/versions")
    public ApiResponse<WorkspaceVersionListResponse> listVersions(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam String scopeDir,
            @RequestParam(defaultValue = "0") @jakarta.validation.constraints.PositiveOrZero int page,
            @RequestParam(defaultValue = "20") @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(100) int size) {
        return ApiResponse.success(versionService.list(actor, id, scopeDir, page, size));
    }

    /** 查询版本详情及分页 manifest。 */
    @GetMapping("/{workspaceId}/versions/{versionId}")
    public ApiResponse<WorkspaceVersionDetailResponse> versionDetail(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID versionId,
            @RequestParam(defaultValue = "0") @jakarta.validation.constraints.PositiveOrZero int page,
            @RequestParam(defaultValue = "50") @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(200) int size) {
        return ApiResponse.success(versionService.detail(actor, workspaceId, versionId, page, size));
    }

    /** 原子恢复 baseline/manual 版本，并安排恢复后的异步 checkpoint。 */
    @PostMapping("/{workspaceId}/versions/{versionId}/restore")
    public ApiResponse<WorkspaceVersionRestoreResponse> restoreVersion(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID versionId,
            @RequestBody(required = false) WorkspaceVersionRestoreRequest request) {
        return ApiResponse.success(restoreService.restore(actor, workspaceId, versionId, request));
    }

    /** 删除 manual 版本；baseline 和 checkpoint 不允许删除。 */
    @DeleteMapping("/{workspaceId}/versions/{versionId}")
    public ResponseEntity<Void> deleteVersion(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @PathVariable UUID versionId) {
        versionService.delete(actor, workspaceId, versionId);
        return ResponseEntity.noContent().build();
    }

    /** 查询任意版本或当前工作副本之间的文件级差异。 */
    @GetMapping("/{workspaceId}/diff")
    public ApiResponse<WorkspaceDiffListResponse> diff(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @RequestParam String scopeDir,
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam(defaultValue = "0") @jakarta.validation.constraints.PositiveOrZero int page,
            @RequestParam(defaultValue = "50") @jakarta.validation.constraints.Min(1)
            @jakarta.validation.constraints.Max(200) int size) {
        return ApiResponse.success(diffService.list(actor, workspaceId, scopeDir, from, to, page, size));
    }

    /** 查询单文件的文本内容差异；二进制或超大文件只返回标记和大小。 */
    @GetMapping("/{workspaceId}/diff/file")
    public ApiResponse<WorkspaceDiffContentResponse> diffFile(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId,
            @RequestParam String scopeDir,
            @RequestParam String from,
            @RequestParam String to,
            @RequestParam String path) {
        return ApiResponse.success(diffService.file(actor, workspaceId, scopeDir, from, to, path));
    }

    /** 从最近 checkpoint 原子恢复缺失或空的工作区目录。 */
    @PostMapping("/{workspaceId}/recover")
    public ApiResponse<WorkspaceRecoveryResponse> recover(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID workspaceId) {
        return ApiResponse.success(recoveryService.recover(actor, workspaceId));
    }

    /** 查询固定 references/raw 目录下已经落盘的原始资料。 */
    @GetMapping("/{id}/materials")
    public ApiResponse<List<WorkspaceMaterialRecord>> listMaterials(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        return ApiResponse.success(materialService.list(actor, id));
    }

    /** 上传原始资料到固定的 references/raw 目录。 */
    @PostMapping(value = "/{id}/materials", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<WorkspaceMaterialUploadResponse> uploadMaterials(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam("files") List<MultipartFile> files) {
        return ApiResponse.success(materialService.upload(actor, id, files));
    }
}
