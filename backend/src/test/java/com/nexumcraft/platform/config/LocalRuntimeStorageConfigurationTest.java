package com.nexumcraft.platform.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

/**
 * 验证本地运行时文件存储统一使用稳定且被 Git 忽略的根目录。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
class LocalRuntimeStorageConfigurationTest {
    /**
     * 开发环境的本地文件存储应由统一运行时根目录派生，并允许专用路径覆盖。
     *
     * @throws IOException 读取开发配置失败
     */
    @Test
    void shouldDeriveDevelopmentStorageFromRuntimeRoot() throws IOException {
        assertThat(load("application-dev.yml", "nexum.root-directory"))
                .contains("${NEXUM_ROOT_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/data}");
        assertThat(load("application-dev.yml", "dinghai.file-storage.local.root"))
                .contains("${NEXUM_SKILL_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/skill-files}");
        assertThat(load("application-dev.yml", "dinghai.file-storage.buckets.versions.local.root"))
                .contains("${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT:"
                        + "${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspace-version-blobs}");
    }

    /**
     * POC 环境的数据库、工作区和文件存储应由统一运行时根目录派生。
     *
     * @throws IOException 读取 POC 配置失败
     */
    @Test
    void shouldDerivePocStorageFromRuntimeRoot() throws IOException {
        assertThat(load("application-poc.yml", "spring.datasource.url"))
                .contains("${NEXUM_POC_DB_PATH:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/nexum-craft.sqlite}");
        assertThat(load("application-poc.yml", "nexum.root-directory"))
                .contains("${NEXUM_ROOT_DIRECTORY:${NEXUM_WORKSPACE_ROOT:"
                        + "${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspaces}}");
        assertThat(load("application-poc.yml", "nexum.workspace-root"))
                .contains("${NEXUM_WORKSPACE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspaces}");
        assertThat(load("application-poc.yml", "dinghai.file-storage.local.root"))
                .contains("${NEXUM_SKILL_STORAGE_ROOT:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/skill-files}");
        assertThat(load("application-poc.yml", "dinghai.file-storage.buckets.versions.local.root"))
                .contains("${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT:"
                        + "${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/workspace-version-blobs}");
    }

    /**
     * 公共日志目录应从统一运行时根目录派生，同时保留专用日志变量覆盖能力。
     *
     * @throws IOException 读取公共配置失败
     */
    @Test
    void shouldDeriveLoggingDirectoriesFromRuntimeRoot() throws IOException {
        assertThat(load("application.yml", "logging.file.path"))
                .contains("${LOG_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/logs}");
        assertThat(load("application.yml", "logging.archive.directory"))
                .contains("${LOG_ARCHIVE_DIRECTORY:${NEXUM_RUNTIME_ROOT:${user.dir}/../runtime}/logs/archive}");
    }

    /**
     * 测试环境应继续使用隔离的临时目录，生产环境应继续要求显式存储路径。
     *
     * @throws IOException 读取测试和生产配置失败
     */
    @Test
    void shouldKeepTestIsolationAndProductionExplicitPaths() throws IOException {
        assertThat(load("application-test.yml", "dinghai.file-storage.local.root"))
                .contains("${NEXUM_TEST_SKILL_STORAGE_ROOT:${java.io.tmpdir}/nexum-craft-skill-files-test}");
        assertThat(load("application-test.yml", "dinghai.file-storage.buckets.versions.local.root"))
                .contains("${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT:"
                        + "${java.io.tmpdir}/nexum-craft-workspace-version-blobs-test}");
        assertThat(load("application-prod.yml", "dinghai.file-storage.local.root"))
                .contains("${NEXUM_SKILL_STORAGE_ROOT}");
        assertThat(load("application-prod.yml", "dinghai.file-storage.buckets.versions.local.root"))
                .contains("${NEXUM_WORKSPACE_VERSION_STORAGE_ROOT}");
    }

    /**
     * 从 classpath YAML 中读取指定配置项。
     *
     * @param fileName 配置文件名
     * @param propertyName 配置项名称
     * @return 配置项原始值
     * @throws IOException 读取配置失败
     */
    private String load(String fileName, String propertyName) throws IOException {
        var resource = new ClassPathResource(fileName);
        return new YamlPropertySourceLoader().load(fileName, resource).stream()
                .map(propertySource -> propertySource.getProperty(propertyName))
                .filter(Objects::nonNull)
                .findFirst()
                .map(Object::toString)
                .orElseThrow(() -> new AssertionError("Missing property: " + propertyName));
    }
}
