package com.nexumcraft.platform.delivery.service;

import java.util.UUID;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.delivery.domain.DeliveryArtifactStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryExecution;
import com.nexumcraft.platform.delivery.domain.DeliveryExecutionKind;
import com.nexumcraft.platform.delivery.domain.DeliveryExecutionStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryRound;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.repository.DeliveryArtifactRepository;
import com.nexumcraft.platform.delivery.repository.DeliveryExecutionRepository;
import com.nexumcraft.platform.delivery.repository.DeliveryRoundRepository;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeliveryExecutionService {
    private final DeliveryRoundRepository roundRepository;
    private final DeliveryArtifactRepository artifactRepository;
    private final DeliveryExecutionRepository executionRepository;
    private final FixedProjectCommandExecutor commandExecutor;
    private final DeliveryWorkflowService workflowService;
    private final DeliveryAuditService auditService;
    private final Path repositoryRoot;

    public DeliveryExecutionService(
            DeliveryRoundRepository roundRepository,
            DeliveryArtifactRepository artifactRepository,
            DeliveryExecutionRepository executionRepository,
            FixedProjectCommandExecutor commandExecutor,
            DeliveryWorkflowService workflowService,
            DeliveryAuditService auditService,
            @Value("${nexum.delivery.repository-root:..}") String repositoryRoot) {
        this.roundRepository = roundRepository;
        this.artifactRepository = artifactRepository;
        this.executionRepository = executionRepository;
        this.commandExecutor = commandExecutor;
        this.workflowService = workflowService;
        this.auditService = auditService;
        this.repositoryRoot = Path.of(repositoryRoot).toAbsolutePath().normalize();
    }

    @Transactional
    public DeliverySnapshot runTests(AuthenticatedUser actor, UUID roundId) {
        findRoundForUpdate(actor, roundId);
        ensureApproved(actor, roundId, DeliveryStage.TESTING);
        var previousExecutions = executionRepository
                .findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc(actor.platformId(), roundId);
        if (previousExecutions.stream().anyMatch(item -> item.getKind() == DeliveryExecutionKind.TEST
                && item.getStatus() == DeliveryExecutionStatus.RUNNING)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        if (previousExecutions.stream().anyMatch(item -> item.getKind() == DeliveryExecutionKind.TEST
                && item.getStatus() == DeliveryExecutionStatus.SUCCEEDED)) {
            return snapshot(actor, roundId);
        }
        DeliveryExecution execution = executionRepository.save(new DeliveryExecution(
                actor.platformId(), roundId, DeliveryExecutionKind.TEST,
                "mvn test + npm run test:unit"));
        execution.start();
        FixedProjectCommandExecutor.CommandResult result = commandExecutor.runTests(repositoryRoot);
        execution.finish(result.success() ? DeliveryExecutionStatus.SUCCEEDED : DeliveryExecutionStatus.FAILED,
                result.exitCode(), result.summary(), result.log(), null, result.success());
        executionRepository.saveAndFlush(execution);
        auditService.record(actor, "DELIVERY_TEST_EXECUTED", String.valueOf(roundId),
                "status=" + execution.getStatus() + ",exitCode=" + result.exitCode());
        if (!result.success()) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_EXECUTION_FAILED);
        }
        return snapshot(actor, roundId);
    }

    @Transactional
    public DeliverySnapshot deploy(AuthenticatedUser actor, UUID roundId) {
        findRoundForUpdate(actor, roundId);
        ensureApproved(actor, roundId, DeliveryStage.DEPLOYMENT);
        var previousExecutions = executionRepository
                .findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc(actor.platformId(), roundId);
        if (previousExecutions.stream().anyMatch(item -> item.getKind() == DeliveryExecutionKind.DEPLOYMENT
                && item.getStatus() == DeliveryExecutionStatus.RUNNING)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        if (previousExecutions.stream().anyMatch(item -> item.getKind() == DeliveryExecutionKind.DEPLOYMENT
                && item.getStatus() == DeliveryExecutionStatus.SUCCEEDED
                && item.isHealthCheckPassed())) {
            return snapshot(actor, roundId);
        }
        if (previousExecutions.stream()
                .noneMatch(item -> item.getKind() == DeliveryExecutionKind.TEST
                        && item.getStatus() == DeliveryExecutionStatus.SUCCEEDED)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
        DeliveryExecution execution = executionRepository.save(new DeliveryExecution(
                actor.platformId(), roundId, DeliveryExecutionKind.DEPLOYMENT,
                "mvn package -DskipTests + npm run build"));
        execution.start();
        FixedProjectCommandExecutor.CommandResult result = commandExecutor.build(repositoryRoot);
        Path deploymentPath = repositoryRoot.resolve(".delivery-runs").resolve(String.valueOf(roundId));
        boolean health = result.success() && materializeDeployment(repositoryRoot, deploymentPath);
        execution.finish(health ? DeliveryExecutionStatus.SUCCEEDED : DeliveryExecutionStatus.FAILED,
                result.exitCode(), health ? "部署与健康检查成功" : result.summary(), result.log(),
                deploymentPath.toString(), health);
        executionRepository.saveAndFlush(execution);
        auditService.record(actor, "DELIVERY_DEPLOYMENT_EXECUTED", String.valueOf(roundId),
                "status=" + execution.getStatus() + ",healthCheck=" + health);
        if (!health) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_EXECUTION_FAILED);
        }
        return snapshot(actor, roundId);
    }

    private boolean materializeDeployment(Path root, Path target) {
        try {
            Files.createDirectories(target.resolve("frontend"));
            Path jar = root.resolve("backend/target/nexum-craft-backend-0.1.0-SNAPSHOT.jar");
            Path dist = root.resolve("frontend/dist");
            if (!Files.isRegularFile(jar) || !Files.isRegularFile(dist.resolve("index.html"))) {
                return false;
            }
            Files.copy(jar, target.resolve(jar.getFileName()), StandardCopyOption.REPLACE_EXISTING);
            try (var files = Files.walk(dist)) {
                files.filter(Files::isRegularFile).forEach(source -> {
                    try {
                        Path relative = dist.relativize(source);
                        Files.createDirectories(target.resolve("frontend").resolve(relative).getParent());
                        Files.copy(source, target.resolve("frontend").resolve(relative),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException exception) {
                        throw new DeploymentCopyException(exception);
                    }
                });
            }
            Files.writeString(target.resolve("manifest.txt"), "round=" + target.getFileName());
            return Files.isRegularFile(target.resolve("manifest.txt"));
        } catch (IOException | DeploymentCopyException exception) {
            return false;
        }
    }

    private void ensureApproved(AuthenticatedUser actor, UUID roundId, DeliveryStage stage) {
        if (!artifactRepository.existsByPlatformIdAndRoundIdAndStageAndStatus(
                actor.platformId(), roundId, stage, DeliveryArtifactStatus.APPROVED)) {
            throw new DeliveryException(ApiErrorCode.DELIVERY_INVALID_STATE);
        }
    }

    private DeliveryRound findRound(AuthenticatedUser actor, UUID roundId) {
        return roundRepository.findByPlatformIdAndId(actor.platformId(), roundId)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
    }

    private DeliveryRound findRoundForUpdate(AuthenticatedUser actor, UUID roundId) {
        return roundRepository.findByPlatformIdAndIdForUpdate(actor.platformId(), roundId)
                .orElseThrow(() -> new DeliveryException(ApiErrorCode.DELIVERY_NOT_FOUND));
    }

    private DeliverySnapshot snapshot(AuthenticatedUser actor, UUID roundId) {
        return workflowService.snapshot(actor, roundId);
    }

    private static final class DeploymentCopyException extends RuntimeException {
        DeploymentCopyException(IOException cause) { super(cause); }
    }
}
