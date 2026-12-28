package com.nexumcraft.platform.article.sharing.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import java.util.Map;

/**
 * 文章共享业务异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public class ArticleShareException extends RuntimeException {
    private final ApiErrorCode errorCode;
    private final Map<String, Object> details;

    /** 创建没有附加详情的共享异常。 */
    public ArticleShareException(ApiErrorCode errorCode) {
        this(errorCode, Map.of());
    }

    /** 创建带安全附加详情的共享异常。 */
    public ArticleShareException(ApiErrorCode errorCode, Map<String, Object> details) {
        super(errorCode.message());
        this.errorCode = errorCode;
        this.details = details == null ? Map.of() : Map.copyOf(details);
    }

    /** 返回稳定错误码。 */
    public ApiErrorCode getErrorCode() { return errorCode; }
    /** 返回安全附加详情。 */
    public Map<String, Object> getDetails() { return details; }
}
