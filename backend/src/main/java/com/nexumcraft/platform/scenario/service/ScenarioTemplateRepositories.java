package com.nexumcraft.platform.scenario.service;

import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionSkillRepository;
import org.springframework.stereotype.Component;

/**
 * 场景模板领域相关仓储依赖集合。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@Component
public class ScenarioTemplateRepositories {
    private final ScenarioTemplateRepository templateRepository;
    private final ScenarioTemplateSkillRepository templateSkillRepository;
    private final ScenarioTemplateVersionRepository versionRepository;
    private final ScenarioTemplateVersionSkillRepository versionSkillRepository;

    /**
     * 创建场景模板仓储依赖集合。
     *
     * @param templateRepository 模板仓储
     * @param templateSkillRepository 模板 Skill 仓储
     * @param versionRepository 模板版本仓储
     * @param versionSkillRepository 版本 Skill 仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateRepositories(ScenarioTemplateRepository templateRepository,
                                        ScenarioTemplateSkillRepository templateSkillRepository,
                                        ScenarioTemplateVersionRepository versionRepository,
                                        ScenarioTemplateVersionSkillRepository versionSkillRepository) {
        this.templateRepository = templateRepository;
        this.templateSkillRepository = templateSkillRepository;
        this.versionRepository = versionRepository;
        this.versionSkillRepository = versionSkillRepository;
    }

    /**
     * 获取模板仓储。
     *
     * @return 模板仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateRepository templateRepository() {
        return templateRepository;
    }

    /**
     * 获取模板 Skill 仓储。
     *
     * @return 模板 Skill 仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateSkillRepository templateSkillRepository() {
        return templateSkillRepository;
    }

    /**
     * 获取模板版本仓储。
     *
     * @return 模板版本仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateVersionRepository versionRepository() {
        return versionRepository;
    }

    /**
     * 获取版本 Skill 仓储。
     *
     * @return 版本 Skill 仓储
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    public ScenarioTemplateVersionSkillRepository versionSkillRepository() {
        return versionSkillRepository;
    }
}
