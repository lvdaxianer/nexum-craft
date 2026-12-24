package com.nexumcraft.platform.project.material.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

class ProjectMaterialTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final UUID PROJECT_ID = UUID.randomUUID();

    @Test
    void createsActiveMaterialAndUpdatesContentWithoutChangingIdentity() {
        ProjectMaterial material = ProjectMaterial.create(
                PLATFORM_ID, PROJECT_ID, "退款规则", "订单已支付后允许退款");
        UUID materialId = material.getId();

        material.update("退款规则 V2", "订单已支付且未结算时允许退款");

        assertThat(materialId).isEqualTo(material.getId());
        assertThat(material.getTitle()).isEqualTo("退款规则 V2");
        assertThat(material.getContent()).contains("未结算");
        assertThat(material.getStatus()).isEqualTo(ProjectMaterialStatus.ACTIVE);
    }

    @Test
    void canDeprecateAndRestoreMaterial() {
        ProjectMaterial material = ProjectMaterial.create(
                PLATFORM_ID, PROJECT_ID, "接口说明", "GET /orders");

        material.deprecate();
        assertThat(material.getStatus()).isEqualTo(ProjectMaterialStatus.DEPRECATED);

        material.restore();
        assertThat(material.getStatus()).isEqualTo(ProjectMaterialStatus.ACTIVE);
    }
}
