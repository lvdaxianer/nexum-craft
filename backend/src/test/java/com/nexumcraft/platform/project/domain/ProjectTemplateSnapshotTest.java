package com.nexumcraft.platform.project.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.TestIds;
import org.junit.jupiter.api.Test;

class ProjectTemplateSnapshotTest {
    @Test
    void allowsPromptlessSnapshot() {
        ProjectTemplateSnapshot snapshot = new ProjectTemplateSnapshot(
                new ProjectTemplateSnapshot.Binding(
                        TestIds.id(1L), null, null, "自定义场景", null, null, null));

        assertThat(snapshot.getPromptId()).isNull();
        assertThat(snapshot.getPromptVersionId()).isNull();
        assertThat(snapshot.getPromptContent()).isNull();
        assertThat(snapshot.getTemplateName()).isEqualTo("自定义场景");
    }
}
