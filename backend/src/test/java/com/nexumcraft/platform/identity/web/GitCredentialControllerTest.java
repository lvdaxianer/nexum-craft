package com.nexumcraft.platform.identity.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import com.nexumcraft.platform.identity.service.GitCredentialService;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** 验证个人 Git 凭据 Controller 委托当前登录用户边界且只返回摘要。 */
@ExtendWith(MockitoExtension.class)
class GitCredentialControllerTest {
    private static final UUID USER_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9ef");
    private static final UUID CREDENTIAL_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9f0");
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            USER_ID, "platform-1", "alice", Set.of(), Set.of());

    @Mock
    private GitCredentialService service;

    @InjectMocks
    private GitCredentialController controller;

    @Test
    void listsOnlySafeCredentialSummariesForTheAuthenticatedUser() {
        GitCredentialResponse response = new GitCredentialResponse(
                CREDENTIAL_ID, "https://git.example.com/", GitCredentialType.HTTPS,
                "alice", true, true, false, Instant.now());
        when(service.list(ACTOR)).thenReturn(List.of(response));

        var result = controller.list(ACTOR);

        assertThat(result.data()).containsExactly(response);
        assertThat(result.data().getFirst().toString()).doesNotContain("token");
        verify(service).list(ACTOR);
    }

    @Test
    void forwardsCreateAndDeleteToTheCurrentUserScopedService() {
        GitCredentialRequest request = new GitCredentialRequest(
                "https://git.example.com/", GitCredentialType.HTTPS,
                "alice", "token", null, true);
        GitCredentialResponse response = new GitCredentialResponse(
                CREDENTIAL_ID, "https://git.example.com/", GitCredentialType.HTTPS,
                "alice", true, true, false, Instant.now());
        when(service.create(ACTOR, request)).thenReturn(response);

        assertThat(controller.create(ACTOR, request).getBody().data()).isEqualTo(response);
        controller.delete(ACTOR, CREDENTIAL_ID);

        verify(service).create(ACTOR, request);
        verify(service).delete(ACTOR, CREDENTIAL_ID);
    }

    @Test
    void returnsTheCopiedSecretWithNoStoreCaching() {
        when(service.copySecret(ACTOR, CREDENTIAL_ID)).thenReturn("token-value");

        var result = controller.copySecret(ACTOR, CREDENTIAL_ID);

        assertThat(result.getBody().data()).isEqualTo("token-value");
        assertThat(result.getHeaders().getCacheControl())
                .isEqualTo(CacheControl.noStore().getHeaderValue());
        verify(service).copySecret(ACTOR, CREDENTIAL_ID);
    }
}
