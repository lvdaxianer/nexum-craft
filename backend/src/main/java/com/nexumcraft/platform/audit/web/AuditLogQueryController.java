package com.nexumcraft.platform.audit.web;

import com.nexumcraft.platform.audit.service.AuditLogException;
import com.nexumcraft.platform.audit.service.AuditLogQueryService;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.UUID;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 平台审计记录查询接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
@RestController
@Validated
@RequestMapping("/api/v1/audit/logs")
public class AuditLogQueryController {
    private final AuditLogQueryService service;

    /**
     * 创建审计查询控制器。
     *
     * @param service 审计查询服务
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    public AuditLogQueryController(AuditLogQueryService service) {
        this.service = service;
    }

    /**
     * 分页查询审计记录。
     *
     * @param keyword 操作者、动作或对象关键字
     * @param result 结果编码
     * @param type 日志类型
     * @param page 页码
     * @param pageSize 页大小
     * @return 审计记录分页
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @GetMapping
    public ApiResponse<PageResponse<AuditLogResponse>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String result,
            @RequestParam(required = false) AuditType type,
            @RequestParam(defaultValue = "1") @Min(1) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int pageSize) {
        return ApiResponse.success(service.findPage(new AuditLogQuery(keyword, result, type, page, pageSize)));
    }

    /**
     * 查询单条审计记录详情。
     *
     * @param id 审计记录主键
     * @return 审计详情或 404
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @GetMapping("/{id}")
    public ApiResponse<AuditLogResponse> detail(@PathVariable UUID id) {
        return service.findById(id)
                .map(ApiResponse::success)
                .orElseThrow(() -> new AuditLogException(ApiErrorCode.NOT_FOUND));
    }
}
