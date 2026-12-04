package com.nexumcraft.platform.delivery.service;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class FixedProjectCommandExecutorTest {
    private final FixedProjectCommandExecutor executor = new FixedProjectCommandExecutor();

    @Test
    void shouldRejectClientProvidedCommands() {
        assertThatThrownBy(() -> executor.run(
                List.of("sh", "-c", "rm -rf /"), Path.of(".")))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
