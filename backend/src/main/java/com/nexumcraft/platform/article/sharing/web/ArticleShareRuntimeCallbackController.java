package com.nexumcraft.platform.article.sharing.web;

import com.nexumcraft.platform.article.sharing.service.ArticleShareRuntimeCallbackService;
import com.nexumcraft.platform.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Runtime 到平台的服务间文章分享回调，不接受模型传入的 scope 或 actor。 */
@RestController
@RequestMapping("/api/internal/nexum/article-shares")
public class ArticleShareRuntimeCallbackController {
    private final ArticleShareRuntimeCallbackService service;

    /** 创建 Runtime 共享回调控制器。 */
    public ArticleShareRuntimeCallbackController(ArticleShareRuntimeCallbackService service) {
        this.service = service;
    }

    /** 按 Runtime Session ID 发布工作区内 Markdown 文件。 */
    @PostMapping
    public ResponseEntity<ApiResponse<ArticleShareResponse>> create(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestHeader(value = "X-Nexum-Runtime-Session", required = false) String runtimeSessionId,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
            @Valid @RequestBody ArticleShareCreateRequest request) {
        ArticleShareResponse response = service.create(
                authorization, runtimeSessionId, idempotencyKey, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success(response));
    }
}
