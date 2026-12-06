package com.nexumcraft.platform.delivery.service;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.delivery.domain.DeliveryExecutionKind;
import com.nexumcraft.platform.delivery.domain.DeliveryExecutionStatus;
import com.nexumcraft.platform.delivery.domain.DeliveryStage;
import com.nexumcraft.platform.delivery.repository.DeliveryExecutionRepository;
import com.nexumcraft.platform.delivery.web.DeliverySnapshot;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest
@ActiveProfiles("test")
class DeliveryWorkflowEndToEndTest {
    private static final Path REPOSITORY_ROOT = Path.of("target/delivery-e2e").toAbsolutePath();

    @Autowired
    private DeliveryWorkflowService workflowService;

    @Autowired
    private DeliveryExecutionService executionService;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private DeliveryExecutionRepository executionRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @MockBean
    private FixedProjectCommandExecutor commandExecutor;

    @DynamicPropertySource
    static void deliveryProperties(DynamicPropertyRegistry registry) {
        registry.add("nexum.delivery.repository-root", REPOSITORY_ROOT::toString);
    }

    @BeforeEach
    void setUpArtifacts() throws IOException {
        Files.createDirectories(REPOSITORY_ROOT.resolve("backend/target"));
        Files.createDirectories(REPOSITORY_ROOT.resolve("frontend/dist"));
        Files.writeString(REPOSITORY_ROOT.resolve("backend/target/nexum-craft-backend-0.1.0-SNAPSHOT.jar"), "jar");
        Files.writeString(REPOSITORY_ROOT.resolve("frontend/dist/index.html"), "<!doctype html>");
        when(commandExecutor.runTests(REPOSITORY_ROOT))
                .thenReturn(new FixedProjectCommandExecutor.CommandResult(true, 0, "测试通过", "test-log"));
        when(commandExecutor.build(REPOSITORY_ROOT))
                .thenReturn(new FixedProjectCommandExecutor.CommandResult(true, 0, "构建通过", "build-log"));
    }

    @AfterEach
    void tearDownArtifacts() throws IOException {
        if (Files.exists(REPOSITORY_ROOT)) {
            try (var paths = Files.walk(REPOSITORY_ROOT)) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> {
                    try {
                        Files.deleteIfExists(path);
                    } catch (IOException exception) {
                        throw new IllegalStateException(exception);
                    }
                });
            }
        }
    }

    @Test
    void runsFromRequirementMaterialThroughDeploymentHealthCheck() {
        PlatformUser user = userRepository.saveAndFlush(new PlatformUser(
                "delivery-e2e", "delivery-operator", "hash", "交付测试人", null, UserStatus.ENABLED));
        AuthenticatedUser actor = new AuthenticatedUser(
                user.getId(), "delivery-e2e", user.getUsername(), Set.of(), Set.of());

        DeliverySnapshot created = workflowService.createRound(
                actor, "workspace-e2e", "需求文档", "从需求到部署的验收目标");
        UUID roundId = created.round().getId();
        workflowService.bindNexumSession(actor, roundId, "session-e2e");

        for (DeliveryStage stage : DeliveryStage.values()) {
            if (stage == DeliveryStage.REQUIREMENT) continue;
            DeliverySnapshot generated = workflowService.generate(
                    actor, roundId, stage, "# " + stage.value() + " 制品");
            workflowService.review(actor, roundId, stage,
                    generated.artifacts().stream()
                            .filter(artifact -> artifact.getStage() == stage)
                            .findFirst().orElseThrow().getArtifactVersion(),
                    true, "人工审核通过");
        }

        DeliverySnapshot tested = executionService.runTests(actor, roundId);
        assertThat(tested.executions()).anySatisfy(execution -> {
            assertThat(execution.getKind()).isEqualTo(DeliveryExecutionKind.TEST);
            assertThat(execution.getStatus()).isEqualTo(DeliveryExecutionStatus.SUCCEEDED);
            assertThat(execution.getLog()).isEqualTo("test-log");
        });
        executionService.runTests(actor, roundId);
        assertThat(executionRepository
                .findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc("delivery-e2e", roundId)
                .stream()
                .filter(execution -> execution.getKind() == DeliveryExecutionKind.TEST)
                .count()).isEqualTo(1);

        DeliverySnapshot deployed = executionService.deploy(actor, roundId);
        var deployment = executionRepository
                .findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc("delivery-e2e", roundId)
                .stream()
                .filter(execution -> execution.getKind() == DeliveryExecutionKind.DEPLOYMENT)
                .findFirst()
                .orElseThrow();

        assertThat(deployment.getStatus()).isEqualTo(DeliveryExecutionStatus.SUCCEEDED);
        assertThat(deployment.isHealthCheckPassed()).isTrue();
        assertThat(Files.isRegularFile(REPOSITORY_ROOT.resolve(".delivery-runs")
                .resolve(String.valueOf(roundId)).resolve("manifest.txt"))).isTrue();
        assertThat(deployed.round().getNexumSessionId()).isEqualTo("session-e2e");

        executionService.deploy(actor, roundId);
        assertThat(executionRepository
                .findByPlatformIdAndRoundIdOrderByCreatedAtAscIdAsc("delivery-e2e", roundId)
                .stream()
                .filter(execution -> execution.getKind() == DeliveryExecutionKind.DEPLOYMENT)
                .count()).isEqualTo(1);

        assertThat(auditLogRepository.findByPlatformIdOrderByCreatedAtDescIdDesc("delivery-e2e"))
                .extracting(AuditLog::getAction)
                .contains("DELIVERY_ROUND_CREATED", "DELIVERY_NEXUM_SESSION_BOUND",
                        "DELIVERY_TEST_EXECUTED", "DELIVERY_DEPLOYMENT_EXECUTED");
    }
}
