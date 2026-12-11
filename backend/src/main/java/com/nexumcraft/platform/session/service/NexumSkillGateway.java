package com.nexumcraft.platform.session.service;

import java.nio.file.Path;

/**
 * 平台后端访问 Nexum Runtime Skill Registry 和会话 Skill 绑定边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public interface NexumSkillGateway {
    /**
     * 注册工作区内已校验的 Skill 目录并返回 Runtime Skill 标识。
     *
     * @param skillDirectory 已校验的 Skill 目录
     * @return Runtime Skill 标识
     */
    String register(Path skillDirectory);

    /**
     * 将 Runtime Skill 幂等启用到目标 Session。
     *
     * @param sessionId 目标 Session ID
     * @param skillId Runtime Skill ID
     */
    void enable(String sessionId, String skillId);
}
