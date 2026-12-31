package com.nexumcraft.platform.mcp.web;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.mcp.domain.McpReviewStatus;
import com.nexumcraft.platform.mcp.service.McpConfigValidationException;
import com.nexumcraft.platform.mcp.service.McpManagementService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.PositiveOrZero;
import java.io.IOException;
import java.util.UUID;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * MCP 平台管理 REST 接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@RestController
@Validated
@RequestMapping("/api/v1/mcps")
public class McpManagementController {
    private final McpManagementService service;

    /**
     * 创建 MCP 管理控制器。
     *
     * @param service MCP 管理服务
     */
    public McpManagementController(McpManagementService service) { this.service = service; }

    /**
     * 上传 JSON/YAML MCP 配置。
     *
     * @param actor 当前平台操作者
     * @param file 配置文件
     * @return 待审核资源摘要
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<McpResourceResponse>> upload(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestPart("file") MultipartFile file) {
        try {
            McpResourceResponse response = service.upload(actor, file.getOriginalFilename(),
                    file.getContentType(), file.getBytes());
            return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
        } catch (IOException exception) {
            throw new McpConfigValidationException("MCP 配置读取失败");
        }
    }

    /** 分页查询 MCP 安全摘要。 */
    @GetMapping
    public ApiResponse<PageResponse<McpResourceResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(required = false) McpReviewStatus status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.list(actor, status, keyword, page, pageSize));
    }

    /** 审核 MCP 当前版本。 */
    @PostMapping("/{id}/review")
    public ApiResponse<McpResourceResponse> review(@AuthenticationPrincipal AuthenticatedUser actor,
                                                    @PathVariable UUID id,
                                                    @Valid @RequestBody McpReviewRequest request) {
        return ApiResponse.success(service.review(actor, id, request));
    }

    /** 启用或停用 MCP。 */
    @PostMapping("/{id}/enabled")
    public ApiResponse<McpResourceResponse> enabled(@AuthenticationPrincipal AuthenticatedUser actor,
                                                    @PathVariable UUID id,
                                                    @Valid @RequestBody McpEnabledRequest request) {
        return ApiResponse.success(service.setEnabled(actor, id, request));
    }

    /** 逻辑删除停用 MCP。 */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser actor,
                                       @PathVariable UUID id,
                                       @RequestParam @PositiveOrZero long resourceLockVersion) {
        service.delete(actor, id, resourceLockVersion);
        return ResponseEntity.noContent().build();
    }
}
