package com.nexumcraft.platform.session.service;

import java.nio.file.Path;
import java.util.List;

/**
 * 平台后端访问 Nexum Runtime Skill Registry 和会话 Skill 绑定边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public interface NexumSkillGateway {
    /**
     * 注册一个 Global Skill。
     *
     * @param skillName Skill 名称
     * @param skillDirectory Runtime 可读的 Skill 目录
     */
    void registerGlobal(String skillName, Path skillDirectory);

    /**
     * 注销一个 Global Skill。
     *
     * @param skillName Skill 名称
     */
    void unregisterGlobal(String skillName);

    /**
     * 将私有 Skill 批量添加到目标 Session。
     *
     * @param sessionId 目标 Session ID
     * @param skills 私有 Skill 来源
     */
    void addToSession(String sessionId, List<SessionSkillSource> skills);

    /** 使用 Runtime 支持的添加/停用接口对账目标 Session 的 personal 来源 Skill。 */
    void replacePersonalSessionSkills(
            String sessionId, List<String> previousSkillNames, List<SessionSkillSource> skills);

    /**
     * Session 私有 Skill 的 Runtime 来源。
     */
    record SessionSkillSource(String name, Path directory) {
    }
}
