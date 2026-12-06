package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * 验证工作区固定目录的用途、受管策略和 Git 默认排除规则。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
class WorkspaceDirectoryCatalogTest {
    private final WorkspaceDirectoryCatalog catalog = new WorkspaceDirectoryCatalog();

    /** 受管目录必须包含 references、artifacts 和 git，other 只能作为非受管目录。 */
    @Test
    void shouldDescribeManagedAndUnmanagedWorkspaceDirectories() {
        assertThat(catalog.definitions()).extracting(WorkspaceDirectoryDefinition::relativePath)
                .containsExactly("references", "artifacts", "git", "other");
        assertThat(catalog.managedScopes()).extracting(WorkspaceDirectoryDefinition::relativePath)
                .containsExactly("references", "artifacts", "git");
        assertThat(catalog.find("other")).get()
                .extracting(WorkspaceDirectoryDefinition::managed)
                .isEqualTo(false);
    }

    /** Git 元数据和常见生成目录必须被过滤，业务代码路径必须保留。 */
    @Test
    void shouldApplyDefaultGitIgnoreRules() {
        assertThat(catalog.isExcluded("git/.git/index")).isTrue();
        assertThat(catalog.isExcluded("git/target/classes/App.class")).isTrue();
        assertThat(catalog.isExcluded("git/node_modules/vue/index.js")).isTrue();
        assertThat(catalog.isExcluded("git/src/main/App.java")).isFalse();
        assertThat(catalog.isExcluded("other/notes.txt")).isFalse();
        assertThat(catalog.isManaged("git/../other/notes.txt")).isFalse();
        assertThat(catalog.isManaged("/git/src/main/App.java")).isFalse();
    }

    /** 受管 scope 列表必须是不可修改的快照，避免调用方改变平台策略。 */
    @Test
    void shouldExposeImmutableDefinitions() {
        List<WorkspaceDirectoryDefinition> definitions = catalog.definitions();

        assertThatThrownBy(() -> definitions.clear())
                .isInstanceOf(UnsupportedOperationException.class);
    }
}
