package com.nexumcraft.platform.common.api;

import java.util.Map;
import java.util.Objects;

/**
 * 对外暴露的统一成功响应模型。
 *
 * @param code 机器可读成功码
 * @param message 面向调用方的安全提示
 * @param data 业务响应数据
 * @param <T> 业务数据类型
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public record ApiResponse<T>(String code, String message, T data) {
    private static final String SUCCESS_CODE = "OK";
    private static final String SUCCESS_MESSAGE = "操作成功";

    /**
     * 规范化成功响应的固定字段。
     *
     * @param code 机器可读成功码
     * @param message 面向调用方的安全提示
     * @param data 业务响应数据
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public ApiResponse {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }

    /**
     * 创建使用默认成功码和提示的响应。
     *
     * @param data 业务响应数据
     * @param <T> 业务数据类型
     * @return 统一成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(SUCCESS_CODE, SUCCESS_MESSAGE, data);
    }

    /**
     * 创建使用调用方提示的成功响应。
     *
     * @param message 面向调用方的安全提示
     * @param data 业务响应数据
     * @param <T> 业务数据类型
     * @return 统一成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(SUCCESS_CODE, message, data);
    }

    /**
     * 创建没有业务数据的成功响应。
     *
     * @return 没有业务数据的统一成功响应
     * @author lvdaxianer@yeah.net
     * @date 2026-12-06
     */
    public static ApiResponse<Map<String, Object>> empty() {
        return success(Map.of());
    }
}
