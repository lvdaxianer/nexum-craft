package com.nexumcraft.platform.audit.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doAnswer;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.audit.domain.TokenUsageEvent;
import com.nexumcraft.platform.audit.repository.TokenUsageEventRepository;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TokenUsageIngestionServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final TokenUsageEventRepository repository = mock(TokenUsageEventRepository.class);
    private final PlatformUserRepository users = mock(PlatformUserRepository.class);
    private final ProjectRepository projects = mock(ProjectRepository.class);
    private final WorkspaceRepository workspaces = mock(WorkspaceRepository.class);
    private TokenUsageIngestionService service;

    @BeforeEach
    void setUp() {
        service = new TokenUsageIngestionService(
                objectMapper, repository, users, projects, workspaces, "sink-token");
        when(users.findByPlatformIdAndId(PLATFORM_ID, TestIds.id(7L))).thenReturn(Optional.of(mock(
                com.nexumcraft.platform.auth.domain.PlatformUser.class)));
        when(projects.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, TestIds.id(1L))).thenReturn(Optional.of(mock(
                com.nexumcraft.platform.project.domain.ProjectConfiguration.class)));
        when(workspaces.findByPlatformIdAndId(PLATFORM_ID, TestIds.id(2L))).thenReturn(Optional.of(mock(
                com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration.class)));
        doAnswer(invocation -> invocation.getArgument(0)).when(repository).saveAndFlush(any(TokenUsageEvent.class));
    }

    @Test
    void storesUsageWhenProviderTokenFieldsAreMissing() throws Exception {
        TokenUsageEvent saved = service.ingest("Bearer sink-token", event("event-1", "run-1"));

        assertThat(saved.getPromptTokens()).isNull();
        assertThat(saved.getCompletionTokens()).isNull();
        assertThat(saved.getModelCalls()).isEqualTo(1);
        verify(repository).saveAndFlush(any(TokenUsageEvent.class));
    }

    @Test
    void returnsExistingEventInsteadOfPersistingDuplicate() throws Exception {
        TokenUsageEvent existing = mock(TokenUsageEvent.class);
        when(repository.findByPlatformIdAndEventIdAndRunId(PLATFORM_ID, "event-1", "run-1"))
                .thenReturn(Optional.of(existing));

        assertThat(service.ingest("Bearer sink-token", event("event-1", "run-1")))
                .isSameAs(existing);
        verify(repository, never()).saveAndFlush(any(TokenUsageEvent.class));
    }

    @Test
    void rejectsContextThatDoesNotBelongToThePlatform() throws Exception {
        when(projects.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, TestIds.id(1L))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.ingest("Bearer sink-token", event("event-1", "run-1")))
                .isInstanceOf(TokenUsageException.class);
        verify(repository, never()).saveAndFlush(any(TokenUsageEvent.class));
    }

    @Test
    void rejectsRequestsWithoutTheInternalSinkToken() throws Exception {
        assertThatThrownBy(() -> service.ingest("Bearer wrong-token", event("event-1", "run-1")))
                .isInstanceOf(TokenUsageException.class)
                .extracting(exception -> ((TokenUsageException) exception).getErrorCode())
                .isEqualTo(com.nexumcraft.platform.common.api.ApiErrorCode.UNAUTHORIZED);
        verify(repository, never()).findByPlatformIdAndEventIdAndRunId(any(), any(), any());
    }

    private JsonNode event(String eventId, String runId) throws Exception {
        return objectMapper.readTree("""
                {
                  "protocol": "nexum.plugin-hook.v1",
                  "eventID": "%s",
                  "eventType": "run.usage",
                  "occurredAt": "2026-12-06T10:00:00Z",
                  "sessionID": "session-1",
                  "runID": "%s",
                  "extensionContext": {
                    "platformId": "platform-1",
                    "userId": "%s",
                    "projectId": "%s",
                    "workspaceId": "%s"
                  },
                  "data": {"modelCalls": 1}
                }
                """.formatted(eventId, runId, TestIds.id(7L), TestIds.id(1L), TestIds.id(2L)));
    }
}
