package com.nexumcraft.platform.skill;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.lvdaxianer.dinghai.filestorage.spring.FileStorageAutoConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/**
 * 验证 Skill 文件存储不会为必需安全配置静默使用生产默认值。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-05
 */
class SkillStorageSecurityConfigurationTest {
    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FileStorageAutoConfiguration.class))
            .withPropertyValues(
                    "dinghai.file-storage.provider=local",
                    "dinghai.file-storage.bucket=skills",
                    "dinghai.file-storage.storage-alias=nexum-craft-skills-test",
                    "dinghai.file-storage.local.root=${java.io.tmpdir}/nexum-craft-skill-files-test",
                    "dinghai.file-storage.security.signing-key=test-signing-key",
                    "dinghai.file-storage.web.enabled=false");

    /**
     * 缺少稳定文件 ID 密钥时必须拒绝启动。
     */
    @Test
    void shouldFailFastWhenStableIdKeyIsMissing() {
        contextRunner.run(context -> {
            assertThat(context).hasFailed();
            assertThat(context.getStartupFailure()).hasMessageContaining("stable ID key");
        });
    }
}
