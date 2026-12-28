package com.nexumcraft.platform.article.sharing.web;

import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.service.ArticleShareDownload;
import com.nexumcraft.platform.article.sharing.service.ArticleShareService;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 快速会话、项目工作区会话和匿名文章共享 REST 接口。 */
@RestController
@Validated
@RequestMapping("/api/v1")
public class ArticleShareController {
    private final ArticleShareService service;

    /** 创建文章共享 REST 控制器。 */
    public ArticleShareController(ArticleShareService service) {
        this.service = service;
    }

    /** 创建快速会话文章共享。 */
    @PostMapping("/sessions/{id}/article-shares")
    public ResponseEntity<ApiResponse<ArticleShareResponse>> createQuick(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ArticleShareCreateRequest request) {
        return created(service.create(actor, ArticleShareScopeType.QUICK_SESSION, id, request, key));
    }

    /** 查询快速会话文章共享列表。 */
    @GetMapping("/sessions/{id}/article-shares")
    public ApiResponse<ArticleSharePageResponse> listQuick(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor, ArticleShareScopeType.QUICK_SESSION, id, page, pageSize));
    }

    /** 撤销快速会话文章共享。 */
    @DeleteMapping("/sessions/{id}/article-shares/{shareId}")
    public ApiResponse<ArticleShareResponse> revokeQuick(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable UUID shareId) {
        return ApiResponse.success(service.revoke(actor, ArticleShareScopeType.QUICK_SESSION, id, shareId));
    }

    /** 创建项目工作区会话文章共享。 */
    @PostMapping("/workspaces/{id}/article-shares")
    public ResponseEntity<ApiResponse<ArticleShareResponse>> createWorkspace(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestHeader("Idempotency-Key") String key,
            @Valid @RequestBody ArticleShareCreateRequest request) {
        return created(service.create(actor, ArticleShareScopeType.WORKSPACE_SESSION, id, request, key));
    }

    /** 查询项目工作区会话文章共享列表。 */
    @GetMapping("/workspaces/{id}/article-shares")
    public ApiResponse<ArticleSharePageResponse> listWorkspace(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor, ArticleShareScopeType.WORKSPACE_SESSION, id, page, pageSize));
    }

    /** 撤销项目工作区会话文章共享。 */
    @DeleteMapping("/workspaces/{id}/article-shares/{shareId}")
    public ApiResponse<ArticleShareResponse> revokeWorkspace(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @PathVariable UUID id,
            @PathVariable UUID shareId) {
        return ApiResponse.success(service.revoke(actor, ArticleShareScopeType.WORKSPACE_SESSION, id, shareId));
    }

    /** 匿名读取已发布的文章快照。 */
    @GetMapping("/public/article-shares/{token}")
    public ApiResponse<ArticleSharePublicResponse> publicRead(@PathVariable String token) {
        return ApiResponse.success(service.publicRead(token));
    }

    /** 匿名下载已发布的文件快照。 */
    @GetMapping("/public/article-shares/{token}/download")
    public ResponseEntity<byte[]> publicDownload(@PathVariable String token) {
        ArticleShareDownload file = service.download(token);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(safeMediaType(file.contentType()));
        headers.setContentLength(file.bytes().length);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename(safeFileName(file.fileName()), StandardCharsets.UTF_8).build());
        headers.setCacheControl("no-store");
        return new ResponseEntity<>(file.bytes(), headers, HttpStatus.OK);
    }

    private ResponseEntity<ApiResponse<ArticleShareResponse>> created(ArticleShareResponse response) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }

    private MediaType safeMediaType(String contentType) {
        try {
            return MediaType.parseMediaType(contentType);
        } catch (IllegalArgumentException exception) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private String safeFileName(String fileName) {
        String safe = fileName == null ? "download" : fileName.replaceAll("[\\r\\n/\\\\]", "_").trim();
        return safe.isBlank() ? "download" : safe;
    }
}
