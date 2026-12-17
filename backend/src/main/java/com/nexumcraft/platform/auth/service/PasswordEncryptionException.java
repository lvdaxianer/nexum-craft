package com.nexumcraft.platform.auth.service;

import com.nexumcraft.platform.common.api.ApiErrorCode;

/**
 * 密码应用层加密协议异常，只暴露稳定错误码。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
public class PasswordEncryptionException extends AuthException {
    /**
     * 创建密码加密协议异常。
     *
     * @param errorCode 对外稳定错误码
     */
    public PasswordEncryptionException(ApiErrorCode errorCode) {
        super(errorCode);
    }
}
