package com.nexumcraft.platform.delivery.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.domain.DeliveryWorkflowException;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class DeliveryWorkflowServiceTest {
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            null, "test-platform", "tester", Set.of("ADMIN"), Set.of());

    @Autowired
    private DeliveryWorkflowService service;

    @Test
    void shouldCreateRequirementAndMoveThroughReviewableStages() {
        DeliverySnapshot created = service.createRound(
                ACTOR, "workspace-service", "需求", "需要一个交付闭环");

        DeliverySnapshot generated = service.generate(
                ACTOR, created.round().getId(), DeliveryStage.PRD, "PRD 内容");
        assertThat(generated.round().getCurrentStage()).isEqualTo(DeliveryStage.PRD);
        assertThat(generated.artifacts())
                .anyMatch(artifact -> artifact.getStage() == DeliveryStage.PRD
                        && artifact.getStatus() == DeliveryArtifactStatus.PENDING_REVIEW);

        DeliverySnapshot approved = service.review(
                ACTOR, created.round().getId(), DeliveryStage.PRD, 1L, true, "通过");
        assertThat(approved.artifacts()).anyMatch(artifact -> artifact.getStage() == DeliveryStage.PRD
                && artifact.getStatus() == DeliveryArtifactStatus.APPROVED);
    }

    @Test
    void shouldRejectSkippingAStage() {
        DeliverySnapshot created = service.createRound(
                ACTOR, "workspace-skip", "需求", "需求正文");

        assertThatThrownBy(() -> service.generate(
                ACTOR, created.round().getId(), DeliveryStage.OPENSPEC, "跳过 PRD"))
                .isInstanceOf(DeliveryWorkflowException.class);
    }
}
