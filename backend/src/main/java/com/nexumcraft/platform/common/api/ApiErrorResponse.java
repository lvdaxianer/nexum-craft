package com.nexumcraft.platform.common.api;

import java.util.Map;

/**
 * 对外暴露的统一错误响应模型。
 *
 * @param errorCode 机器可读错误码
 * @param message 中文安全提示
 * @param traceId 请求关联标识
 * @param details 安全且结构化的附加信息
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
public record ApiErrorResponse(
        String errorCode,
        String message,
        String traceId,
        Map<String, Object> details) {

    /**
     * 规范化错误详情，避免响应中出现可变集合或空值。
     *
     * @param errorCode 机器可读错误码
     * @param message 中文安全提示
     * @param traceId 请求关联标识
     * @param details 安全且结构化的附加信息
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public ApiErrorResponse {
        details = details == null ? Map.of() : Map.copyOf(details);
    }

    /**
     * 创建一个没有附加详情的错误响应。
     *
     * @param errorCode 错误码
     * @param traceId 请求关联标识
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static ApiErrorResponse of(ApiErrorCode errorCode, String traceId) {
        return new ApiErrorResponse(errorCode.code(), errorCode.message(), traceId, Map.of());
    }

    /**
     * 创建一个带安全结构化详情的错误响应。
     *
     * @param errorCode 错误码
     * @param traceId 请求关联标识
     * @param details 安全且结构化的附加信息
     * @return 统一错误响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    public static ApiErrorResponse of(
            ApiErrorCode errorCode, String traceId, Map<String, Object> details) {
        return new ApiErrorResponse(errorCode.code(), errorCode.message(), traceId, details);
    }

}
