package com.nexumcraft.platform.skill.web;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.service.SkillFileDownload;
import com.nexumcraft.platform.skill.service.SkillAuditService;
import com.nexumcraft.platform.skill.service.SkillGlobalReferenceService;
import com.nexumcraft.platform.skill.service.PersonalSkillLibraryService;
import com.nexumcraft.platform.skill.service.SkillResourceService;
import com.nexumcraft.platform.skill.service.SkillUpload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Objects;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.validation.annotation.Validated;

/**
 * Skill 广场 REST 接口。
 */
@RestController
@Validated
@RequestMapping("/api/v1/skills")
public class SkillController {
    private final SkillResourceService service;
    private final SkillAuditService auditService;
    private final SkillGlobalReferenceService globalReferenceService;
    private final PersonalSkillLibraryService personalSkillLibraryService;

    /**
     * 创建 Skill 控制器。
     *
     * @param service Skill 资源服务
     */
    public SkillController(SkillResourceService service, SkillAuditService auditService,
                           SkillGlobalReferenceService globalReferenceService,
                           PersonalSkillLibraryService personalSkillLibraryService) {
        this.service = service;
        this.auditService = auditService;
        this.globalReferenceService = globalReferenceService;
        this.personalSkillLibraryService = personalSkillLibraryService;
    }

    /**
     * 查询审核 Tab。
     */
    @GetMapping
    public ApiResponse<PageResponse<SkillResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @Valid SkillQuery query) {
        return ApiResponse.success(service.list(actor.platformId(), query));
    }

    /**
     * 查询可用于项目和场景模板绑定的 Skill 选项。
     */
    @GetMapping("/options")
    public ApiResponse<List<SkillResponse>> options(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.success(service.listOptions(actor.platformId()));
    }

    /** 查询当前用户的个人 Skill，包括个人上传和已加入的公共 Skill。 */
    @GetMapping("/mine")
    public ApiResponse<List<SkillResponse>> personalSkills(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        List<SkillResponse> skills = personalSkillLibraryService.list(actor.platformId(), actor.id())
                .stream().map(SkillResponse::from).toList();
        return ApiResponse.success(skills);
    }

    /** 上传个人 Skill，沿用 Skill 广场的 ZIP 校验和存储规则但跳过审核。 */
    @PostMapping(value = "/mine", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SkillUploadResponse>> uploadPersonal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestPart("file") MultipartFile file) throws IOException {
        Objects.requireNonNull(file, "file");
        SkillUpload upload = toUpload(file);
        List<SkillResource> saved = service.uploadPersonal(actor.platformId(), actor.id(), upload);
        saved.forEach(resource -> auditService.record(
                actor, "PERSONAL_SKILL_UPLOADED", resource.getId(), "name=" + resource.getName()));
        SkillUploadResponse response = new SkillUploadResponse(saved.stream()
                .map(SkillResponse::from).toList());
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    /** 将一个公共 Skill 加入当前用户的个人库。 */
    @PutMapping("/mine/{id}")
    public ResponseEntity<Void> addPersonalSkill(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        personalSkillLibraryService.add(actor.platformId(), actor.id(), id);
        auditService.record(actor, "PERSONAL_SKILL_ADDED", id, "source=marketplace");
        return ResponseEntity.noContent().build();
    }

    /** 移除当前用户对公共 Skill 的个人库绑定。 */
    @DeleteMapping("/mine/{id}")
    public ResponseEntity<Void> removePersonalSkill(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        personalSkillLibraryService.remove(actor.platformId(), actor.id(), id);
        auditService.record(actor, "PERSONAL_SKILL_REMOVED", id, "source=marketplace");
        return ResponseEntity.noContent().build();
    }

    /**
     * 查询逻辑 Skill 的版本历史。
     */
    @GetMapping("/{id}/versions")
    public ApiResponse<PageResponse<SkillVersionResponse>> versions(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Positive int page,
            @RequestParam(defaultValue = "20") @Positive int pageSize) {
        return ApiResponse.success(service.listVersions(actor.platformId(), id, page, Math.min(pageSize, 100)));
    }

    /**
     * 上传 Skill 包，首次进入待审核状态。
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<SkillUploadResponse>> upload(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestPart("file") MultipartFile file) throws IOException {
        Objects.requireNonNull(file, "file");
        SkillUpload upload = toUpload(file);
        List<SkillResource> saved = service.uploadBatch(actor.platformId(), upload);
        saved.forEach(resource -> auditService.record(
                actor, "SKILL_UPLOADED", resource.getId(), "name=" + resource.getName()));
        SkillUploadResponse response = new SkillUploadResponse(saved.stream()
                .map(SkillResponse::from).toList());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(response));
    }

    /**
     * 下载 Skill 包内容。
     */
    @GetMapping("/{id}/content")
    public ResponseEntity<StreamingResponseBody> content(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id) {
        SkillFileDownload download = service.openContent(actor.platformId(), id);
        StreamingResponseBody body = output -> stream(download, output);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .contentLength(download.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=skill.zip")
                .body(body);
    }

    /**
     * 下载指定 Skill 版本。
     */
    @GetMapping("/{id}/versions/{version}/content")
    public ResponseEntity<StreamingResponseBody> versionContent(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable @Positive long version) {
        SkillFileDownload download = service.openVersionContent(actor.platformId(), id, version);
        StreamingResponseBody body = output -> stream(download, output);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .contentLength(download.contentLength())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=skill.zip")
                .body(body);
    }

    /**
     * 审核通过或驳回资源。
     */
    @PostMapping("/{id}/review")
    public ApiResponse<SkillResponse> review(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @org.springframework.web.bind.annotation.RequestBody SkillReviewRequest request) {
        SkillResource saved = request.decision() == SkillReviewDecision.APPROVE
                ? service.approve(actor.platformId(), id, request.version(), actor.username())
                : service.reject(actor.platformId(), id, request.version(), request.comment());
        auditService.record(actor, "SKILL_REVIEWED", id, "decision=" + request.decision());
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 审核指定 Skill 版本。
     */
    @PostMapping("/{id}/versions/{version}/review")
    public ApiResponse<SkillVersionResponse> reviewVersion(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable @Positive long version,
            @Valid @org.springframework.web.bind.annotation.RequestBody SkillReviewRequest request) {
        SkillVersionResponse saved = request.decision() == SkillReviewDecision.APPROVE
                ? service.approveVersion(actor.platformId(), id, version, request.version(),
                        actor.username())
                : service.rejectVersion(actor.platformId(), id, version, request.version(),
                        request.comment());
        auditService.record(actor, "SKILL_VERSION_REVIEWED", id,
                "version=" + version + ",decision=" + request.decision());
        return ApiResponse.success(saved);
    }

    /**
     * 将审核通过的 Skill 版本显式设置为当前版本。
     */
    @PostMapping("/{id}/versions/{version}/current")
    public ApiResponse<SkillResponse> currentVersion(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable @Positive long version,
            @Valid @org.springframework.web.bind.annotation.RequestBody SkillCurrentVersionRequest request) {
        SkillResource saved = service.setCurrentVersion(
                actor.platformId(), id, version, request.version());
        auditService.record(actor, "SKILL_CURRENT_VERSION_CHANGED", id,
                "version=" + version);
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 启用或停用资源。
     */
    @PostMapping("/{id}/enabled")
    public ApiResponse<SkillResponse> enabled(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @org.springframework.web.bind.annotation.RequestBody SkillEnabledRequest request) {
        SkillResource saved = request.enabled()
                ? service.enable(actor.platformId(), id, request.version())
                : service.disable(actor.platformId(), id, request.version());
        auditService.record(actor, "SKILL_ENABLED_CHANGED", id, "enabled=" + request.enabled());
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 将当前 Skill 引用到 Runtime Global Registry。
     */
    @PostMapping("/{id}/global")
    public ApiResponse<SkillResponse> referenceGlobal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @org.springframework.web.bind.annotation.RequestBody
            SkillGlobalReferenceRequest request) {
        SkillResource saved = globalReferenceService.reference(
                actor.platformId(), id, request.version());
        auditService.record(actor, "SKILL_GLOBAL_REFERENCED", id,
                "version=" + saved.getVersion());
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 取消当前 Skill 的 Runtime Global Registry 引用。
     */
    @DeleteMapping("/{id}/global")
    public ApiResponse<SkillResponse> cancelGlobal(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam @PositiveOrZero long version) {
        SkillResource saved = globalReferenceService.cancel(
                actor.platformId(), id, version);
        auditService.record(actor, "SKILL_GLOBAL_UNREFERENCED", id,
                "version=" + saved.getVersion());
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 发布或下架资源。
     */
    @PostMapping("/{id}/publication")
    public ApiResponse<SkillResponse> publication(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @Valid @org.springframework.web.bind.annotation.RequestBody SkillPublicationRequest request) {
        SkillResource saved = request.published()
                ? service.publish(actor.platformId(), id, request.version())
                : service.unpublish(actor.platformId(), id, request.version());
        auditService.record(actor, "SKILL_PUBLICATION_CHANGED", id,
                "published=" + request.published());
        return ApiResponse.success(SkillResponse.from(saved));
    }

    /**
     * 删除已停用且已下架资源。
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam @PositiveOrZero long version) {
        service.delete(actor.platformId(), id, version);
        auditService.record(actor, "SKILL_DELETED", id, "version=" + version);
        return ResponseEntity.noContent().build();
    }

    private void stream(SkillFileDownload download, java.io.OutputStream output) {
        try (download) {
            download.content().transferTo(output);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private SkillUpload toUpload(MultipartFile file) throws IOException {
        byte[] content = file.getBytes();
        String contentType = file.getContentType() == null
                ? MediaType.APPLICATION_OCTET_STREAM_VALUE : file.getContentType();
        return new SkillUpload(file.getOriginalFilename(), contentType, content.length,
                () -> new ByteArrayInputStream(content));
    }
}
