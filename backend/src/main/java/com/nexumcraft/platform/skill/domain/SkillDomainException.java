package com.nexumcraft.platform.skill.domain;

/**
 * Skill 领域规则异常。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public class SkillDomainException extends RuntimeException {
    private final SkillErrorCode code;

    /**
     * 创建 Skill 领域异常。
     *
     * @param code 领域错误分类
     */
    public SkillDomainException(SkillErrorCode code) {
        super(code.name());
        this.code = code;
    }

    /**
     * 返回领域错误分类。
     *
     * @return 错误分类
     */
    public SkillErrorCode getCode() {
        return code;
    }
}
