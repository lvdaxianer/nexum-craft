package com.nexumcraft.platform.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * 验证统一审计写入器的分类、中文语义和敏感字段治理。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-16
 */
class AuditLogWriterTest {
    private static final String PLATFORM_ID = "company-demo";

    /**
     * 验证操作审计保存为操作类型并使用后端中文回退标签。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    @Test
    void shouldSaveReadableOperationAuditWithoutCredentials() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        when(repository.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        AuditLogWriter writer = new AuditLogWriter(repository);
        AuditEvent event = new AuditEvent(
                AuditType.OPERATION,
                UUID.randomUUID(),
                "admin",
                "WORKSPACE_RENAMED",
                "",
                "WORKSPACE",
                "",
                "workspace-1",
                "主线开发",
                "SUCCESS",
                "trace-1",
                "10.0.0.8",
                "Browser/1.0",
                "{\"password\":\"secret\",\"message\":\"ok\"}");

        AuditLog saved = writer.save(PLATFORM_ID, event);

        assertThat(saved.getAuditType()).isEqualTo(AuditType.OPERATION);
        assertThat(saved.getActionLabel()).isEqualTo("重命名工作区");
        assertThat(saved.getTargetTypeLabel()).isEqualTo("工作区");
        assertThat(saved.getTargetName()).isEqualTo("主线开发");
        assertThat(saved.getClientIp()).isEqualTo("10.0.0.8");
        assertThat(saved.getDetails()).contains("[REDACTED]").doesNotContain("secret");
        verify(repository).save(any(AuditLog.class));
    }
}
