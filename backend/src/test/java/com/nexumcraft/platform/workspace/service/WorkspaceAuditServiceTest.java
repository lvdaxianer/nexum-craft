package com.nexumcraft.platform.workspace.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * 验证工作区审计记录保存认证用户账号快照。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-17
 */
class WorkspaceAuditServiceTest {
    /**
     * 验证直接写入的工作区审计记录包含登录账号。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldSaveAuthenticatedUsernameInAuditRecord() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        when(repository.save(any(AuditLog.class))).thenAnswer(invocation -> invocation.getArgument(0));
        WorkspaceAuditService service = new WorkspaceAuditService(repository);
        AuthenticatedUser actor = new AuthenticatedUser(
                UUID.randomUUID(), "company-demo", "admin", Set.of(), Set.of());

        service.record(actor, "WORKSPACE_RENAMED", UUID.randomUUID(), "projectId=project-1");

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertThat(saved.getActorAccount()).isEqualTo("admin");
    }
}
