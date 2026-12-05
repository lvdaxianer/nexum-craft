package com.nexumcraft.platform.project.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.project.service.ProjectManagementService;
import com.nexumcraft.platform.project.service.ProjectProvisioningService;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * 项目管理 REST 接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@RestController
@Validated
@RequestMapping("/api/v1/projects")
public class ProjectController {
    private final ProjectManagementService service;
    private final ProjectProvisioningService provisioningService;

    public ProjectController(
            ProjectManagementService service,
            ProjectProvisioningService provisioningService) {
        this.service = service;
        this.provisioningService = provisioningService;
    }

    @GetMapping
    public List<ProjectResponse> list(@AuthenticationPrincipal AuthenticatedUser actor) {
        return service.list(actor);
    }

    @GetMapping("/{id}")
    public ProjectResponse get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return service.get(actor, id);
    }

    @PostMapping
    public ResponseEntity<ProjectResponse> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ProjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(actor, request));
    }

    @PostMapping("/provision")
    public ResponseEntity<ProjectProvisionResponse> provision(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid @RequestBody ProjectProvisionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(provisioningService.provision(actor, request));
    }

    @GetMapping("/{id}/provisioning")
    public ProjectProvisionResponse provisioning(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        return provisioningService.latest(actor, id);
    }

    @PutMapping("/{id}")
    public ProjectResponse update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id,
            @Valid @RequestBody ProjectRequest request) {
        return service.update(actor, id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable @Positive Long id) {
        service.delete(actor, id);
        return ResponseEntity.noContent().build();
    }
}
