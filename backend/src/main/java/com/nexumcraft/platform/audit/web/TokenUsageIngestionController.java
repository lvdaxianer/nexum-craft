package com.nexumcraft.platform.audit.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.nexumcraft.platform.audit.service.TokenUsageIngestionService;
import com.nexumcraft.platform.common.api.ApiResponse;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 接收 Runtime 内部 Token 用量事件，不对浏览器开放业务入口。 */
@RestController
@RequestMapping("/api/internal/nexum/token-usage")
public class TokenUsageIngestionController {
    private final TokenUsageIngestionService service;

    /**
     * 创建 Token 用量内部接收控制器。
     *
     * @param service Token 用量接收服务
     */
    public TokenUsageIngestionController(TokenUsageIngestionService service) {
        this.service = service;
    }

    /**
     * 接收一条由 Runtime Plugin Hook 发送的用量事件。
     *
     * @param authorization Runtime 内部共享密钥
     * @param event Hook 事件信封
     * @return 已接收结果
     */
    @PostMapping
    public ResponseEntity<ApiResponse<Map<String, Object>>> ingest(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
            @RequestBody JsonNode event) {
        service.ingest(authorization, event);
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .body(ApiResponse.success(Map.of("accepted", true)));
    }
}
