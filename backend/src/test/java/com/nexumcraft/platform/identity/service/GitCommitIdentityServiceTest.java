package com.nexumcraft.platform.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.identity.web.GitCommitIdentityRequest;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GitCommitIdentityServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private static final UUID USER_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9ef");
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            USER_ID, PLATFORM_ID, "alice", Set.of(), Set.of());

    @Mock
    private PlatformUserRepository repository;

    @Mock
    private PlatformProperties platformProperties;

    @Test
    void exposesFallbackIdentityAndPersistsOptionalOverrides() {
        PlatformUser user = new PlatformUser(
                PLATFORM_ID, "alice", "hash", "Alice", null, UserStatus.ENABLED);
        user.changeEmail("alice@example.com");
        when(platformProperties.getPlatformId()).thenReturn(PLATFORM_ID);
        when(repository.findByPlatformIdAndId(PLATFORM_ID, USER_ID)).thenReturn(Optional.of(user));
        when(repository.saveAndFlush(user)).thenReturn(user);

        GitCommitIdentityService service = new GitCommitIdentityService(repository, platformProperties);

        assertThat(service.get(ACTOR).resolvedName()).isEqualTo("Alice");
        assertThat(service.get(ACTOR).resolvedEmail()).isEqualTo("alice@example.com");

        GitCommitIdentityRequest request = new GitCommitIdentityRequest("Alice Dev", "dev@example.com");
        assertThat(service.update(ACTOR, request).resolvedName()).isEqualTo("Alice Dev");
        assertThat(service.update(ACTOR, request).resolvedEmail()).isEqualTo("dev@example.com");
        assertThat(user.getGitName()).isEqualTo("Alice Dev");
        assertThat(user.getGitEmail()).isEqualTo("dev@example.com");
    }
}
