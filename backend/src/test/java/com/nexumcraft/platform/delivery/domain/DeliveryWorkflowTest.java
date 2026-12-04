package com.nexumcraft.platform.delivery.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class DeliveryWorkflowTest {

    @Test
    void shouldAllowOnlyTheNextStageAfterPreviousApproval() {
        assertThatCode(() -> DeliveryWorkflow.ensureStageCanStart(
                DeliveryStage.PRD, DeliveryStage.REQUIREMENT, DeliveryArtifactStatus.APPROVED))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> DeliveryWorkflow.ensureStageCanStart(
                DeliveryStage.DEVELOPMENT, DeliveryStage.REQUIREMENT, DeliveryArtifactStatus.APPROVED))
                .isInstanceOf(DeliveryWorkflowException.class);
    }

    @Test
    void shouldRejectGenerationWhileStageIsAlreadyInProgress() {
        assertThatThrownBy(() -> DeliveryWorkflow.ensureCanGenerate(DeliveryArtifactStatus.GENERATING))
                .isInstanceOf(DeliveryWorkflowException.class);
    }

    @Test
    void shouldAllowARejectedStageToCreateTheNextImmutableVersion() {
        assertThatCode(() -> DeliveryWorkflow.ensureCanRegenerate(
                DeliveryArtifactStatus.REJECTED, 2L))
                .doesNotThrowAnyException();

        assertThatThrownBy(() -> DeliveryWorkflow.ensureCanRegenerate(
                DeliveryArtifactStatus.APPROVED, 2L))
                .isInstanceOf(DeliveryWorkflowException.class);
    }
}
