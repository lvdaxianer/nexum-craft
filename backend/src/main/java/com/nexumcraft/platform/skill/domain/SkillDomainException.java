package com.nexumcraft.platform.skill.domain;

/**
 * Skill 领域规则异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillDomainException extends RuntimeException {
    private final SkillErrorCode code;
    private final String userMessage;

    /**
     * 创建 Skill 领域异常。
     *
     * @param code 领域错误分类
     */
    public SkillDomainException(SkillErrorCode code) {
        this(code, "");
    }

    /**
     * 创建带用户可操作提示的 Skill 领域异常。
     *
     * @param code 领域错误分类
     * @param userMessage 面向用户的安全提示，可为空
     */
    public SkillDomainException(SkillErrorCode code, String userMessage) {
        super(userMessage == null || userMessage.isBlank() ? code.name() : userMessage);
        this.code = code;
        this.userMessage = userMessage == null ? "" : userMessage;
    }

    /**
     * 返回领域错误分类。
     *
     * @return 错误分类
     */
    public SkillErrorCode getCode() {
        return code;
    }

    /**
     * 返回面向用户的安全提示。
     *
     * @return 用户提示，未提供时为空字符串
     */
    public String getUserMessage() {
        return userMessage;
    }
}
