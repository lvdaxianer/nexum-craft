package com.nexumcraft.platform.audit.web;

import com.nexumcraft.platform.audit.service.TokenUsageQueryService;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Token 用量排行榜查询接口。 */
@RestController
@Validated
@RequestMapping("/api/v1/audit")
public class TokenUsageQueryController {
    private final TokenUsageQueryService service;

    /** 创建 Token 用量查询控制器。 */
    public TokenUsageQueryController(TokenUsageQueryService service) {
        this.service = service;
    }

    /** 查询当前用户按项目排行的 Token 用量。 */
    @GetMapping("/token-usage")
    public ApiResponse<TokenUsageAuditResponse> query(
            @AuthenticationPrincipal AuthenticatedUser actor,
            @RequestParam(defaultValue = "DAY") TokenUsagePeriod period,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) UUID projectId,
            @RequestParam(required = false) UUID userId,
            @RequestParam(required = false) UUID workspaceId,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.query(actor,
                new TokenUsageQuery(period, date, projectId, userId, workspaceId, page, pageSize)));
    }
}
