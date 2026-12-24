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

    @Test
    void storesAttachmentMetadataAndReturnsDefensiveDownloadBytes() {
        ProjectMaterial material = ProjectMaterial.create(
                PLATFORM_ID, PROJECT_ID, "接口附件", "");
        byte[] source = new byte[]{1, 2, 3};

        material.attachFile("接口说明.pdf", "application/pdf", source);
        source[0] = 9;
        byte[] downloaded = material.downloadContent();
        downloaded[1] = 8;

        assertThat(material.getOriginalFilename()).isEqualTo("接口说明.pdf");
        assertThat(material.getContentType()).isEqualTo("application/pdf");
        assertThat(material.getFileSize()).isEqualTo(3L);
        assertThat(material.isDownloadable()).isTrue();
        assertThat(material.downloadContent()).containsExactly(1, 2, 3);
    }

    @Test
    void downloadsLatestEditedTextInsteadOfStaleUploadedBytes() {
        ProjectMaterial material = ProjectMaterial.create(
                PLATFORM_ID, PROJECT_ID, "规则", "旧内容");
        material.attachFile("规则.md", "text/markdown", "旧内容".getBytes());

        material.update("规则", "新内容");

        assertThat(new String(material.downloadContent())).isEqualTo("新内容");
    }

    @Test
    void keepsLargeMarkdownContentWithoutAnArtificialApplicationLimit() {
        String content = "正文".repeat(100_001);

        ProjectMaterial material = ProjectMaterial.create(
                PLATFORM_ID, PROJECT_ID, "大资料", content);

        assertThat(material.getContent()).hasSize(content.length());
    }
}
