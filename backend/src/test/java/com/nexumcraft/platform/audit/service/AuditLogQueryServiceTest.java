package com.nexumcraft.platform.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditType;
import com.nexumcraft.platform.audit.repository.AuditLogRepository;
import com.nexumcraft.platform.audit.web.AuditLogQuery;
import com.nexumcraft.platform.audit.web.AuditLogResponse;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

/**
 * 验证审计查询服务的分页、平台隔离和详情脱敏契约。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-15
 */
class AuditLogQueryServiceTest {
    private static final String PLATFORM_ID = "company-demo";

    /**
     * 验证查询只返回当前平台的有界分页，并映射关键审计字段。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    @Test
    void shouldReturnBoundedPlatformPageWithSafeDetails() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PlatformProperties properties = mock(PlatformProperties.class);
        AuditLog entry = mockEntry("完成工作区创建", "trace-1");
        when(properties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.search(eq(PLATFORM_ID), eq("工作区"), eq("SUCCESS"),
                isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(entry), Pageable.ofSize(1), 1));

        AuditLogQueryService service = new AuditLogQueryService(repository, userRepository, properties);
        PageResponse<AuditLogResponse> response = service.findPage(
                new AuditLogQuery("工作区", "SUCCESS", 1, 1));

        assertThat(response.total()).isEqualTo(1);
        assertThat(response.items()).hasSize(1);
        assertThat(response.items().getFirst().auditType()).isEqualTo(AuditType.OPERATION);
        assertThat(response.items().getFirst().actorAccount()).isEqualTo("admin");
        assertThat(response.items().getFirst().actionLabel()).isEqualTo("创建工作区");
        assertThat(response.items().getFirst().targetTypeLabel()).isEqualTo("工作区");
        assertThat(response.items().getFirst().targetName()).isEqualTo("主线开发");
        assertThat(response.items().getFirst().clientIp()).isEqualTo("10.0.0.8");
        assertThat(response.items().getFirst().details()).doesNotContain("secret-token");
        assertThat(response.items().getFirst().details()).contains("[REDACTED]");
        verify(repository).search(eq(PLATFORM_ID), eq("工作区"), eq("SUCCESS"),
                isNull(), any(Pageable.class));
    }

    /**
     * 验证默认审计查询使用有类型的空筛选值，避免 PostgreSQL 将空参数推断为 bytea。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-16
     */
    @Test
    void shouldUseTypedEmptyFiltersForDefaultPage() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PlatformProperties properties = mock(PlatformProperties.class);
        when(properties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.search(eq(PLATFORM_ID), eq(""), eq(""), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), Pageable.ofSize(20), 0));

        AuditLogQueryService service = new AuditLogQueryService(repository, userRepository, properties);
        PageResponse<AuditLogResponse> response = service.findPage(
                new AuditLogQuery(null, null, 1, 20));

        assertThat(response.items()).isEmpty();
        verify(repository).search(eq(PLATFORM_ID), eq(""), eq(""), isNull(), any(Pageable.class));
    }

    /** 验证登录与操作日志可以按类型分开查询。 */
    @Test
    void shouldPassAuditTypeFilterToRepository() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PlatformProperties properties = mock(PlatformProperties.class);
        when(properties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.search(eq(PLATFORM_ID), eq(""), eq(""), eq(AuditType.LOGIN), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), Pageable.ofSize(20), 0));

        AuditLogQueryService service = new AuditLogQueryService(repository, userRepository, properties);
        service.findPage(new AuditLogQuery(null, null, AuditType.LOGIN, 1, 20));

        verify(repository).search(eq(PLATFORM_ID), eq(""), eq(""), eq(AuditType.LOGIN), any(Pageable.class));
    }

    /** 验证历史记录缺少中文快照时由后端目录回退。 */
    @Test
    void shouldFallbackReadableLabelsForHistory() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PlatformProperties properties = mock(PlatformProperties.class);
        AuditLog history = mock(AuditLog.class);
        when(properties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.search(eq(PLATFORM_ID), eq(""), eq(""), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(history), Pageable.ofSize(20), 1));
        when(history.getId()).thenReturn(UUID.randomUUID());
        when(history.getCreatedAt()).thenReturn(Instant.parse("2026-12-15T08:00:00Z"));
        when(history.getAuditType()).thenReturn(null);
        when(history.getActorAccount()).thenReturn("admin");
        when(history.getAction()).thenReturn("LOGIN");
        when(history.getTargetType()).thenReturn("ACCOUNT");
        when(history.getResult()).thenReturn("SUCCESS");

        AuditLogResponse response = new AuditLogQueryService(repository, userRepository, properties)
                .findPage(new AuditLogQuery(null, null, 1, 20)).items().getFirst();

        assertThat(response.auditType()).isEqualTo(AuditType.OPERATION);
        assertThat(response.actionLabel()).isEqualTo("登录");
        assertThat(response.targetTypeLabel()).isEqualTo("账号");
        assertThat(response.actorName()).isEqualTo("admin");
    }

    /**
     * 验证历史记录账号为空时只从同平台用户回退登录名。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Test
    void shouldFallbackBlankActorAccountToSamePlatformUsername() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        PlatformUserRepository userRepository = mock(PlatformUserRepository.class);
        PlatformProperties properties = mock(PlatformProperties.class);
        AuditLog history = mock(AuditLog.class);
        PlatformUser user = mock(PlatformUser.class);
        UUID actorUserId = UUID.randomUUID();
        when(properties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.search(eq(PLATFORM_ID), eq(""), eq(""), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(history), Pageable.ofSize(20), 1));
        when(history.getId()).thenReturn(UUID.randomUUID());
        when(history.getCreatedAt()).thenReturn(Instant.parse("2026-12-15T08:00:00Z"));
        when(history.getActorUserId()).thenReturn(actorUserId);
        when(history.getActorAccount()).thenReturn("");
        when(history.getAuditType()).thenReturn(AuditType.OPERATION);
        when(history.getAction()).thenReturn("WORKSPACE_RENAMED");
        when(history.getTargetType()).thenReturn("WORKSPACE");
        when(history.getTargetId()).thenReturn("workspace-1");
        when(history.getResult()).thenReturn("SUCCESS");
        when(user.getId()).thenReturn(actorUserId);
        when(user.getDisplayName()).thenReturn("平台管理员");
        when(user.getUsername()).thenReturn("admin");
        when(userRepository.findByPlatformIdAndIdIn(eq(PLATFORM_ID), any()))
                .thenReturn(List.of(user));

        AuditLogResponse response = new AuditLogQueryService(repository, userRepository, properties)
                .findPage(new AuditLogQuery(null, null, 1, 20)).items().getFirst();

        assertThat(response.actorName()).isEqualTo("平台管理员");
        assertThat(response.actorAccount()).isEqualTo("admin");
    }

    /**
     * 构造包含敏感详情的审计记录，验证查询层不会直接暴露令牌。
     *
     * @param details 详情文本
     * @param traceId 链路标识
     * @return 审计记录桩
     * @author lvdaxianer@yeah.net
     * @date 2026-12-15
     */
    private AuditLog mockEntry(String details, String traceId) {
        AuditLog entry = mock(AuditLog.class);
        when(entry.getId()).thenReturn(UUID.randomUUID());
        when(entry.getCreatedAt()).thenReturn(Instant.parse("2026-12-15T08:00:00Z"));
        when(entry.getActorUserId()).thenReturn(UUID.randomUUID());
        when(entry.getAuditType()).thenReturn(AuditType.OPERATION);
        when(entry.getActorAccount()).thenReturn("admin");
        when(entry.getAction()).thenReturn("WORKSPACE_CREATED");
        when(entry.getActionLabel()).thenReturn("创建工作区");
        when(entry.getTargetType()).thenReturn("WORKSPACE");
        when(entry.getTargetTypeLabel()).thenReturn("工作区");
        when(entry.getTargetId()).thenReturn("workspace-1");
        when(entry.getTargetName()).thenReturn("主线开发");
        when(entry.getResult()).thenReturn("SUCCESS");
        when(entry.getClientIp()).thenReturn("10.0.0.8");
        when(entry.getUserAgent()).thenReturn("Browser/1.0");
        when(entry.getTraceId()).thenReturn(traceId);
        when(entry.getDetails()).thenReturn("{\"token\":\"secret-token\",\"message\":\"" + details + "\"}");
        return entry;
    }
}
