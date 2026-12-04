package com.nexumcraft.platform.delivery.domain;

/**
 * 交付六阶段状态机的纯领域规则。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-04
 */
public final class DeliveryWorkflow {
    private DeliveryWorkflow() {
    }

    public static void ensureStageCanStart(
            DeliveryStage target,
            DeliveryStage current,
            DeliveryArtifactStatus currentStatus) {
        if (target.order() != current.order() + 1
                || currentStatus != DeliveryArtifactStatus.APPROVED) {
            throw new DeliveryWorkflowException("前置交付阶段尚未审核通过");
        }
    }

    public static void ensureCanGenerate(DeliveryArtifactStatus status) {
        if (status == DeliveryArtifactStatus.GENERATING) {
            throw new DeliveryWorkflowException("交付制品正在生成中");
        }
        if (status == DeliveryArtifactStatus.PENDING_REVIEW
                || status == DeliveryArtifactStatus.APPROVED) {
            throw new DeliveryWorkflowException("当前制品仍需完成审核后才能重新生成");
        }
    }

    public static void ensureCanRegenerate(DeliveryArtifactStatus status, Long previousVersion) {
        if (status != DeliveryArtifactStatus.REJECTED || previousVersion == null || previousVersion < 1) {
            throw new DeliveryWorkflowException("只有被拒绝的制品可以创建新版本");
        }
    }
}
