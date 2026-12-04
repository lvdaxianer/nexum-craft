package com.nexumcraft.platform.delivery.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.delivery.domain.DeliveryArtifact;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryMaterial;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class DeliveryPersistenceTest {
    @Autowired
    private EntityManager entityManager;

    @Autowired
    private DeliveryMaterialRepository materials;

    @Autowired
    private DeliveryRoundRepository rounds;

    @Autowired
    private DeliveryArtifactRepository artifacts;

    @Test
    void shouldPersistMaterialRoundAndImmutableArtifactVersion() {
        DeliveryMaterial material = materials.saveAndFlush(new DeliveryMaterial(
                "test-platform", "workspace-1", "POC", "需求正文"));
        DeliveryRound round = rounds.saveAndFlush(new DeliveryRound(
                "test-platform", "workspace-1", material.getId()));
        DeliveryArtifact artifact = artifacts.saveAndFlush(new DeliveryArtifact(
                "test-platform", round.getId(), DeliveryStage.REQUIREMENT, 1L, null,
                DeliveryArtifactStatus.APPROVED, "需求正文"));

        assertThat(artifacts.findTopByPlatformIdAndRoundIdAndStageOrderByArtifactVersionDesc(
                "test-platform", round.getId(), DeliveryStage.REQUIREMENT))
                .get()
                .extracting(DeliveryArtifact::getId, DeliveryArtifact::getContent)
                .containsExactly(artifact.getId(), "需求正文");

        round.bindNexumSession("session-persisted");
        round.recordNexumSequence(7);
        rounds.saveAndFlush(round);
        entityManager.clear();

        DeliveryRound recovered = rounds.findById(round.getId()).orElseThrow();
        assertThat(recovered.getNexumSessionId()).isEqualTo("session-persisted");
        assertThat(recovered.getNexumLastSequence()).isEqualTo(7L);
    }
}
