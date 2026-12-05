package com.nexumcraft.platform.skill.service;

/**
 * Skill 文件存储失败异常，不向调用方暴露 provider 细节。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillStorageException extends RuntimeException {
    /**
     * 创建无细节的文件存储异常。
     */
    public SkillStorageException() {
        super("skill file storage failed");
    }

    /**
     * 包装底层存储异常。
     *
     * @param cause 底层异常
     */
    public SkillStorageException(Throwable cause) {
        super("skill file storage failed", cause);
    }
}
