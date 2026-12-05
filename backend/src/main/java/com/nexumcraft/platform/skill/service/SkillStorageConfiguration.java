package com.nexumcraft.platform.skill.service;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Skill 包校验边界配置。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@Configuration
public class SkillStorageConfiguration {
    private static final long MAX_ARCHIVE_BYTES = 100L * 1024 * 1024;
    private static final int MAX_ENTRY_COUNT = 2000;
    private static final long MAX_EXPANDED_BYTES = 500L * 1024 * 1024;

    /**
     * 创建有界 Skill 包校验器。
     *
     * @return Skill 包校验器
     */
    @Bean
    public SkillPackageValidator skillPackageValidator() {
        return new SkillPackageValidator(MAX_ARCHIVE_BYTES, MAX_ENTRY_COUNT, MAX_EXPANDED_BYTES);
    }
}
