package com.nexumcraft.platform.skill.domain;

/**
 * Skill 领域的稳定业务错误分类。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
public enum SkillErrorCode {
    /** 资源或名称不符合领域约束。 */
    INVALID_RESOURCE,
    /** 资源尚未审核通过。 */
    REVIEW_REQUIRED,
    /** 已启用同名资源不能被覆盖。 */
    ENABLED_NAME_CONFLICT,
    /** 当前状态不允许删除。 */
    DELETE_NOT_ALLOWED,
    /** 请求携带的版本已过期。 */
    VERSION_CONFLICT,
    /** 同一逻辑 Skill 已保存相同内容。 */
    DUPLICATE_VERSION_CONTENT,
    /** 选择当前版本前必须完成审核。 */
    CURRENT_VERSION_REQUIRED,
    /** 当前状态不允许执行操作。 */
    INVALID_STATE,
    /** 资源不存在。 */
    NOT_FOUND
}
