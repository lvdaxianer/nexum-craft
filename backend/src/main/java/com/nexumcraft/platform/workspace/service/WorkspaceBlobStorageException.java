package com.nexumcraft.platform.workspace.service;

/**
 * 工作区 blob 存储失败异常，不向调用方暴露 provider 细节。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
public class WorkspaceBlobStorageException extends RuntimeException {
    /** 创建无底层细节的存储异常。 */
    public WorkspaceBlobStorageException() {
        super("workspace blob storage failed");
    }

    /**
     * 包装底层存储异常。
     *
     * @param cause 底层异常
     */
    public WorkspaceBlobStorageException(Throwable cause) {
        super("workspace blob storage failed", cause);
    }
}
