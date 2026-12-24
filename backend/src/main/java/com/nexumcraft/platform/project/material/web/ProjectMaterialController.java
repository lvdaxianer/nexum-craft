package com.nexumcraft.platform.project.material.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.material.service.ProjectMaterialService;
import com.nexumcraft.platform.project.material.service.ProjectMaterialAiAccessService;
import com.nexumcraft.platform.project.material.service.ProjectMaterialDownload;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSearchResponse;
import com.nexumcraft.platform.project.service.ProjectException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 项目资料库 REST 接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@RestController
@Validated
@RequestMapping("/api/v1/projects/{projectId}/materials")
public class ProjectMaterialController {
    private static final long MAX_UPLOAD_BYTES = 10_000_000L;

    private final ProjectMaterialService service;
    private final ProjectMaterialAiAccessService aiAccessService;

    /** 创建项目资料库控制器。 */
    public ProjectMaterialController(ProjectMaterialService service,
                                     ProjectMaterialAiAccessService aiAccessService) {
        this.service = service;
        this.aiAccessService = aiAccessService;
    }

    /** 分页查询项目资料。 */
    @GetMapping
    public ApiResponse<PageResponse<ProjectMaterialSummaryResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "false") boolean includeDeprecated,
            @RequestParam(required = false) String groupName,
            @RequestParam(required = false) String kind,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor, projectId, keyword, includeDeprecated, groupName, kind, page, pageSize));
    }

    /** 读取项目资料详情。 */
    @GetMapping("/{materialId}")
    public ApiResponse<ProjectMaterialResponse> get(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId) {
        return ApiResponse.success(service.get(actor, projectId, materialId));
    }

    /** 为项目会话提供正常且允许 AI 读取的资料搜索。 */
    @GetMapping("/ai-search")
    public ApiResponse<PageResponse<ProjectMaterialSearchResponse>> aiSearch(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String groupName,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "10") @Min(1) @Max(20) int pageSize) {
        return ApiResponse.success(aiAccessService.search(actor, projectId, keyword, groupName,
                tags, page, pageSize));
    }

    /** 为项目会话读取一篇正常且允许 AI 读取的资料正文。 */
    @GetMapping("/ai-read/{materialId}")
    public ApiResponse<ProjectMaterialResponse> aiRead(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId) {
        return ApiResponse.success(aiAccessService.read(actor, projectId, materialId));
    }

    /** 创建 Markdown 项目资料。 */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<ProjectMaterialResponse>> create(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @Valid @RequestBody ProjectMaterialCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(service.create(actor, projectId, request)));
    }

    /** 上传项目资料；Markdown/TXT 可在线编辑，其他格式作为附件下载。 */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<ProjectMaterialResponse>> upload(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) String groupName,
            @RequestParam(required = false) String tags) {
        if (!isValidUpload(file)) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_UPLOAD_INVALID);
        }
        try {
            return ResponseEntity.status(HttpStatus.CREATED)
                    .body(ApiResponse.success(service.upload(actor, projectId,
                            file.getOriginalFilename(), file.getContentType(), file.getBytes(),
                            groupName, parseTags(tags))));
        } catch (IOException exception) {
            throw new ProjectException(ApiErrorCode.PROJECT_MATERIAL_UPLOAD_INVALID);
        }
    }

    /** 下载项目资料原文件。 */
    @GetMapping("/{materialId}/download")
    public ResponseEntity<byte[]> download(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId) {
        ProjectMaterialDownload download = service.download(actor, projectId, materialId);
        MediaType mediaType;
        try {
            mediaType = MediaType.parseMediaType(download.contentType());
        } catch (IllegalArgumentException exception) {
            mediaType = MediaType.APPLICATION_OCTET_STREAM;
        }
        return ResponseEntity.ok().contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(download.filename(), StandardCharsets.UTF_8).build().toString())
                .body(download.content());
    }

    /** 更新项目资料。 */
    @PutMapping("/{materialId}")
    public ApiResponse<ProjectMaterialResponse> update(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId,
            @Valid @RequestBody ProjectMaterialRequest request) {
        return ApiResponse.success(service.update(actor, projectId, materialId, request));
    }

    /** 废弃项目资料。 */
    @PostMapping("/{materialId}/deprecate")
    public ApiResponse<ProjectMaterialResponse> deprecate(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId,
            @RequestParam @Min(0) long version) {
        return ApiResponse.success(service.deprecate(actor, projectId, materialId, version));
    }

    /** 恢复项目资料。 */
    @PostMapping("/{materialId}/restore")
    public ApiResponse<ProjectMaterialResponse> restore(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID projectId,
            @PathVariable UUID materialId,
            @RequestParam @Min(0) long version) {
        return ApiResponse.success(service.restore(actor, projectId, materialId, version));
    }

    /** 校验上传文件的大小和基本元数据。 */
    private boolean isValidUpload(MultipartFile file) {
        return file != null && !file.isEmpty() && file.getOriginalFilename() != null
                && !file.getOriginalFilename().isBlank() && file.getSize() <= MAX_UPLOAD_BYTES;
    }

    /** 解析逗号分隔的资料标签。 */
    private List<String> parseTags(String tags) {
        return tags == null ? List.of() : Arrays.stream(tags.split(","))
                .map(String::trim).filter(value -> !value.isBlank()).distinct().limit(16).toList();
    }
}
