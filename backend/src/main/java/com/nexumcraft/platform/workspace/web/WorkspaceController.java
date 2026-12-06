package com.nexumcraft.platform.workspace.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.workspace.service.CodingWorkspaceService;
import com.nexumcraft.platform.workspace.service.WorkspaceManagementService;
import com.nexumcraft.platform.workspace.service.WorkspaceTerminalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 工作区、任务和快照 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/workspaces")
public class WorkspaceController {
    private final WorkspaceManagementService service;
    private final CodingWorkspaceService codingService;
    private final WorkspaceTerminalService terminalService;

    public WorkspaceController(
            WorkspaceManagementService service,
            CodingWorkspaceService codingService,
            WorkspaceTerminalService terminalService) {
        this.service = service;
        this.codingService = codingService;
        this.terminalService = terminalService;
    }

    @PostMapping("/{id}/terminal/exec")
    public TerminalExecResponse terminalExec(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody TerminalExecRequest request) {
        return terminalService.exec(actor, id, request);
    }

    @PostMapping(value = "/{id}/terminal/upload", consumes = org.springframework.http.MediaType.MULTIPART_FORM_DATA_VALUE)
    public TerminalUploadResponse terminalUpload(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @RequestParam("file") org.springframework.web.multipart.MultipartFile file,
            @RequestParam(value = "cwd", required = false) String cwd) {
        return terminalService.upload(actor, id, cwd, file);
    }

    @GetMapping("/{id}/coding")
    public CodingWorkspaceResponse coding(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return codingService.get(actor, id);
    }

    @PutMapping("/{id}/files/{fileId}")
    public CodingFileResponse saveFile(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @PathVariable String fileId,
            @Valid @RequestBody CodingFileRequest request) {
        return codingService.saveFile(actor, id, fileId, request);
    }

    @PostMapping("/{id}/terminal")
    public List<CodingTerminalLineResponse> terminal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody CodingTerminalRequest request) {
        return codingService.runTerminal(actor, id, request);
    }

    @GetMapping
    public List<WorkspaceResponse> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) @Positive Long projectId) {
        return service.list(actor, projectId);
    }

    @GetMapping("/{id}")
    public WorkspaceResponse get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return service.get(actor, id);
    }

    @PostMapping
    public ResponseEntity<WorkspaceResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody WorkspaceRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(actor, request));
    }

    @PostMapping("/{id}/clone")
    public ResponseEntity<WorkspaceResponse> clone(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody WorkspaceCloneRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.clone(actor, id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{workspaceId}/tasks/{taskId}/cancel")
    public WorkspaceResponse cancelTask(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long workspaceId,
            @PathVariable @Positive Long taskId) {
        return service.cancelTask(actor, workspaceId, taskId);
    }

    @PostMapping("/{workspaceId}/tasks/{taskId}/retry")
    public WorkspaceResponse retryTask(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long workspaceId,
            @PathVariable @Positive Long taskId) {
        return service.retryTask(actor, workspaceId, taskId);
    }

    @GetMapping("/{id}/snapshots")
    public List<WorkspaceSnapshotResponse> listSnapshots(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return service.listSnapshots(actor, id);
    }

    @PostMapping("/{id}/snapshots")
    public ResponseEntity<WorkspaceSnapshotResponse> createSnapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody WorkspaceSnapshotRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.createSnapshot(actor, id, request));
    }

    @PostMapping("/{workspaceId}/snapshots/{snapshotId}/restore")
    public WorkspaceResponse restoreSnapshot(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long workspaceId,
            @PathVariable @Positive Long snapshotId) {
        return service.restoreSnapshot(actor, workspaceId, snapshotId);
    }
}
