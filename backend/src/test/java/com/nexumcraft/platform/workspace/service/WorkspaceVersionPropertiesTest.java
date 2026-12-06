package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;

/** 验证版本同步与 GC 的运维配置边界。 */
class WorkspaceVersionPropertiesTest {
    @Test
    void shouldExposeOperationalDefaults() {
        WorkspaceVersionProperties properties = new WorkspaceVersionProperties();

        assertThat(properties.getGcInitialDelay()).isEqualTo(Duration.ofHours(1));
        assertThat(properties.getGcInterval()).isEqualTo(Duration.ofHours(1));
        assertThat(properties.getSyncInterval()).isEqualTo(Duration.ofSeconds(60));
        assertThat(properties.isStartupRecoveryCheckEnabled()).isTrue();
    }

    @Test
    void shouldRejectInvalidGcSchedule() {
        WorkspaceVersionProperties properties = new WorkspaceVersionProperties();

        assertThatThrownBy(() -> properties.setGcInterval(Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> properties.setGcInitialDelay(Duration.ofSeconds(-1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
