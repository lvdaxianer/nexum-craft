package com.nexumcraft.platform.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.audit.repository.TokenUsageEventRepository;
import com.nexumcraft.platform.audit.web.TokenUsageAuditResponse;
import com.nexumcraft.platform.audit.web.TokenUsagePeriod;
import com.nexumcraft.platform.audit.web.TokenUsageProjectRanking;
import com.nexumcraft.platform.audit.web.TokenUsageQuery;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;

class TokenUsageQueryServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private final TokenUsageEventRepository repository = mock(TokenUsageEventRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), PLATFORM_ID, "alice", Set.of(), Set.of());
    private TokenUsageQueryService service;

    @BeforeEach
    void setUp() {
        service = new TokenUsageQueryService(
                repository, projects, workspaces,
                Clock.fixed(Instant.parse("2026-12-06T01:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void usesShanghaiDayBoundaryAndReturnsProjectRanking() {
        TokenUsageEventRepository.UsageAggregate userAggregate =
                aggregate(120L, 30L, 90L, 120L, 2L, 1L);
        when(repository.aggregate(
                eq(PLATFORM_ID), eq(TestIds.id(7L)), any(), any(), any(), any()))
                .thenReturn(userAggregate);
        TokenUsageEventRepository.ProjectUsageAggregate projectAggregate =
                projectAggregate(TestIds.id(1L), 120L);
        when(repository.aggregateByProject(
                eq(PLATFORM_ID), eq(TestIds.id(7L)), any(), any(), any(), any(), any()))
                .thenReturn(List.of(projectAggregate));
        when(repository.countProjects(
                eq(PLATFORM_ID), eq(TestIds.id(7L)), any(), any(), any(), any()))
                .thenReturn(1L);
        com.nexumcraft.platform.project.domain.ProjectConfiguration project =
                mockProject(TestIds.id(1L), "主项目");
        when(projects.findByPlatformIdAndIdInAndDeletedFalse(eq(PLATFORM_ID), eq(List.of(TestIds.id(1L)))))
                .thenReturn(List.of(project));

        TokenUsageAuditResponse response = service.query(
                actor, new TokenUsageQuery(TokenUsagePeriod.DAY, null, null, null, null, 1, 20));

        assertThat(response.from()).isEqualTo(Instant.parse("2026-12-05T16:00:00Z"));
        assertThat(response.to()).isEqualTo(Instant.parse("2026-12-06T16:00:00Z"));
        assertThat(response.currentUser().totalTokens()).isEqualTo(120L);
        assertThat(response.projects().items()).singleElement()
                .extracting(TokenUsageProjectRanking::projectName)
                .isEqualTo("主项目");
        verify(repository).aggregate(
                eq(PLATFORM_ID), eq(TestIds.id(7L)),
                eq(response.from()), eq(response.to()), eq(null), eq(null));
    }

    @Test
    void resolvesMonthAndYearBoundariesInShanghai() {
        TokenUsageEventRepository.UsageAggregate emptyAggregate =
                aggregate(0L, 0L, 0L, 0L, 0L, 0L);
        when(repository.aggregate(any(), any(), any(), any(), any(), any()))
                .thenReturn(emptyAggregate);
        when(repository.aggregateByProject(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(List.of());
        when(repository.countProjects(any(), any(), any(), any(), any(), any()))
                .thenReturn(0L);

        TokenUsageAuditResponse month = service.query(actor,
                new TokenUsageQuery(TokenUsagePeriod.MONTH,
                        java.time.LocalDate.of(2026, 12, 15), null, null, null, 1, 20));
        TokenUsageAuditResponse year = service.query(actor,
                new TokenUsageQuery(TokenUsagePeriod.YEAR,
                        java.time.LocalDate.of(2026, 12, 15), null, null, null, 1, 20));

        assertThat(month.from()).isEqualTo(Instant.parse("2026-11-30T16:00:00Z"));
        assertThat(month.to()).isEqualTo(Instant.parse("2026-12-31T16:00:00Z"));
        assertThat(year.from()).isEqualTo(Instant.parse("2025-12-31T16:00:00Z"));
        assertThat(year.to()).isEqualTo(Instant.parse("2026-12-31T16:00:00Z"));
        assertThat(month.projects().items()).isEmpty();
    }

    @Test
    void rejectsAUserFilterThatIsNotTheAuthenticatedUser() {
        TokenUsageQuery query = new TokenUsageQuery(
                TokenUsagePeriod.DAY, null, null, TestIds.id(8L), null, 1, 20);

        assertThatThrownBy(() -> service.query(actor, query))
                .isInstanceOf(TokenUsageException.class)
                .extracting(exception -> ((TokenUsageException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.FORBIDDEN);
    }

    private TokenUsageEventRepository.UsageAggregate aggregate(
            Long prompt, Long completion, Long context, Long total,
            Long modelCalls, Long eventCount) {
        TokenUsageEventRepository.UsageAggregate aggregate = mock(TokenUsageEventRepository.UsageAggregate.class);
        when(aggregate.getPromptTokens()).thenReturn(prompt);
        when(aggregate.getCompletionTokens()).thenReturn(completion);
        when(aggregate.getContextTokens()).thenReturn(context);
        when(aggregate.getTotalTokens()).thenReturn(total);
        when(aggregate.getModelCalls()).thenReturn(modelCalls);
        when(aggregate.getEventCount()).thenReturn(eventCount);
        return aggregate;
    }

    private TokenUsageEventRepository.ProjectUsageAggregate projectAggregate(UUID projectId, Long total) {
        TokenUsageEventRepository.ProjectUsageAggregate aggregate =
                mock(TokenUsageEventRepository.ProjectUsageAggregate.class);
        when(aggregate.getProjectId()).thenReturn(projectId);
        when(aggregate.getPromptTokens()).thenReturn(total);
        when(aggregate.getCompletionTokens()).thenReturn(0L);
        when(aggregate.getContextTokens()).thenReturn(0L);
        when(aggregate.getTotalTokens()).thenReturn(total);
        when(aggregate.getModelCalls()).thenReturn(2L);
        when(aggregate.getEventCount()).thenReturn(1L);
        return aggregate;
    }

    private com.nexumcraft.platform.project.domain.ProjectConfiguration mockProject(
            UUID id, String name) {
        com.nexumcraft.platform.project.domain.ProjectConfiguration project = mock(
                com.nexumcraft.platform.project.domain.ProjectConfiguration.class);
        when(project.getId()).thenReturn(id);
        when(project.getName()).thenReturn(name);
        return project;
    }
}
