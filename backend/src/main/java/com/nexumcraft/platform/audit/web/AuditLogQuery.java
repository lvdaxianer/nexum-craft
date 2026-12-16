package com.nexumcraft.platform.audit.web;

import com.nexumcraft.platform.audit.domain.AuditType;

/**
 * 审计记录查询条件。
 *
 * @param keyword 操作者、动作或对象关键字
 * @param result 结果筛选，支持 SUCCESS 或 FAILED
 * @param auditType 日志类型筛选，支持 LOGIN 或 OPERATION
 * @param page 页码，从 1 开始
 * @param pageSize 页大小
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
public record AuditLogQuery(
        String keyword, String result, AuditType auditType, int page, int pageSize) {
    /** 保留旧调用方构造方式，默认不筛选日志类型。 */
    public AuditLogQuery(String keyword, String result, int page, int pageSize) {
        this(keyword, result, null, page, pageSize);
    }
}
