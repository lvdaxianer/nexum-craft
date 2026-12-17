package com.nexumcraft.platform.project.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.TestIds;
import org.junit.jupiter.api.Test;

class ProjectOwnershipTest {
    @Test
    void projectStoresTheAuthenticatedOwner() {
        var ownerId = TestIds.id(41L);
        ProjectConfiguration project = new ProjectConfiguration(
                "test-platform", ownerId, "个人项目", "说明", ProjectType.BLANK,
                "空白目录", TestIds.id(42L), TestIds.id(43L));

        assertThat(project.getOwnerId()).isEqualTo(ownerId);
    }
}
