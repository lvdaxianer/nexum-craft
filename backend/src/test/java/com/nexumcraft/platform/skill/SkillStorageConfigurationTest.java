package com.nexumcraft.platform.skill;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.lvdaxianer.dinghai.filestorage.core.FileStorage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证 Skill 文件存储使用应用配置创建 Dinghai 存储契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
@SpringBootTest
@ActiveProfiles("test")
class SkillStorageConfigurationTest {
    @Autowired
    private FileStorage fileStorage;

    /**
     * 验证测试环境存在可注入的文件存储实现。
     */
    @Test
    void shouldCreateConfiguredFileStorage() {
        assertThat(fileStorage).isNotNull();
    }
}
