package com.nexumcraft.platform.delivery.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class FixedProjectCommandExecutorTest {
    @Test
    void rejectsCommandsOutsideTheRepositoryAllowList() {
        FixedProjectCommandExecutor executor = new FixedProjectCommandExecutor();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> executor.run(List.of("sh", "-c", "rm -rf ."), Path.of(".")))
                .withMessage("命令不在交付白名单中");
    }

    @Test
    void recordsTimeoutAsFailedEvidence() {
        FixedProjectCommandExecutor executor = new FixedProjectCommandExecutor(
                Duration.ofMillis(25),
                (command, directory) -> new ProcessBuilder("sh", "-c", "sleep 1")
                        .redirectErrorStream(true)
                        .start());

        FixedProjectCommandExecutor.CommandResult result = executor.run(
                List.of("mvn", "test"), Path.of("."));

        assertThat(result.success()).isFalse();
        assertThat(result.exitCode()).isEqualTo(124);
        assertThat(result.summary()).isEqualTo("命令执行超时");
    }
}
