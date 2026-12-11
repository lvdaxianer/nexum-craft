package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import org.springframework.stereotype.Component;

/**
 * 场景模板源 Prompt/Skill 仓储依赖集合。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Component
public class ScenarioTemplateSourceRepositories {
    private final PromptResourceRepository promptRepository;
    private final PromptVersionRepository promptVersionRepository;
    private final SkillResourceRepository skillRepository;
    private final SkillResourceVersionRepository skillVersionRepository;

    /**
     * 创建源资源仓储依赖集合。
     *
     * @param promptRepository Prompt 仓储
     * @param promptVersionRepository Prompt 版本仓储
     * @param skillRepository Skill 仓储
     * @param skillVersionRepository Skill 版本仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateSourceRepositories(PromptResourceRepository promptRepository,
                                              PromptVersionRepository promptVersionRepository,
                                              SkillResourceRepository skillRepository,
                                              SkillResourceVersionRepository skillVersionRepository) {
        this.promptRepository = promptRepository;
        this.promptVersionRepository = promptVersionRepository;
        this.skillRepository = skillRepository;
        this.skillVersionRepository = skillVersionRepository;
    }

    /**
     * 获取 Prompt 仓储。
     *
     * @return Prompt 仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public PromptResourceRepository promptRepository() {
        return promptRepository;
    }

    /**
     * 获取 Prompt 版本仓储。
     *
     * @return Prompt 版本仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public PromptVersionRepository promptVersionRepository() {
        return promptVersionRepository;
    }

    /**
     * 获取 Skill 仓储。
     *
     * @return Skill 仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public SkillResourceRepository skillRepository() {
        return skillRepository;
    }

    /**
     * 获取 Skill 版本仓储。
     *
     * @return Skill 版本仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public SkillResourceVersionRepository skillVersionRepository() {
        return skillVersionRepository;
    }
}
