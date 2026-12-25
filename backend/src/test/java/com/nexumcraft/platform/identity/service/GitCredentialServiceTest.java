package com.nexumcraft.platform.identity.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.identity.domain.GitCredential;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import com.nexumcraft.platform.identity.repository.GitCredentialRepository;
import com.nexumcraft.platform.identity.web.GitCredentialRequest;
import com.nexumcraft.platform.model.service.ModelCredentialCipher;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class GitCredentialServiceTest {
    private static final String PLATFORM_ID = "platform-1";
    private static final UUID USER_ID = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9ef");
    private static final AuthenticatedUser ACTOR = new AuthenticatedUser(
            USER_ID, PLATFORM_ID, "alice", Set.of(), Set.of());

    @Mock
    private GitCredentialRepository repository;

    @Mock
    private ModelCredentialCipher cipher;

    @Test
    void resolvesTheLongestEnabledPrefixForTheCurrentUser() {
        GitCredential broad = credential("https://git.example.com/", "broad-cipher");
        GitCredential team = credential("https://git.example.com/team-a/", "team-cipher");
        when(repository.findByPlatformIdAndUserIdAndEnabledTrue(PLATFORM_ID, USER_ID))
                .thenReturn(List.of(broad, team));
        when(cipher.decrypt("team-cipher")).thenReturn("team-token");

        GitCredentialMaterial material = service().resolve(ACTOR,
                "https://git.example.com/team-a/app.git").orElseThrow();

        assertThat(material.type()).isEqualTo(GitCredentialType.HTTPS);
        assertThat(material.secret()).isEqualTo("team-token");
        verify(cipher).decrypt("team-cipher");
        verify(cipher, never()).decrypt("broad-cipher");
    }

    @Test
    void rejectsAmbiguousEnabledPrefixesInsteadOfPickingRandomly() {
        when(repository.findByPlatformIdAndUserIdAndEnabledTrue(PLATFORM_ID, USER_ID))
                .thenReturn(List.of(
                        credential("https://git.example.com/team-a/", "first"),
                        credential("https://git.example.com/team-a/", "second")));

        assertThatThrownBy(() -> service().resolve(ACTOR,
                "https://git.example.com/team-a/app.git"))
                .isInstanceOf(GitCredentialException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.GIT_CREDENTIAL_CONFLICT);
        verify(cipher, never()).decrypt(anyString());
    }

    @Test
    void storesSecretsOnlyAfterTheEncryptionKeyIsAvailable() {
        GitCredentialRequest request = new GitCredentialRequest(
                "https://git.example.com/team-a/", GitCredentialType.HTTPS,
                "alice", "token-value", null, true);
        when(cipher.encrypt("token-value"))
                .thenThrow(new IllegalStateException("模型凭据主密钥未配置"));

        assertThatThrownBy(() -> service().create(ACTOR, request))
                .isInstanceOf(GitCredentialException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.GIT_CREDENTIAL_KEY_UNAVAILABLE);
        verify(repository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void listsOnlyTheCurrentUsersCredentialsWithoutDecryptingOrReturningSecrets() {
        GitCredential credential = credential("https://git.example.com/", "ciphertext");
        when(repository.findByPlatformIdAndUserIdOrderByUpdatedAtDesc(PLATFORM_ID, USER_ID))
                .thenReturn(List.of(credential));

        var response = service().list(ACTOR).getFirst();

        assertThat(response.matchPrefix()).isEqualTo("https://git.example.com/");
        assertThat(response.secretConfigured()).isTrue();
        assertThat(response.toString()).doesNotContain("ciphertext");
        verify(cipher, never()).decrypt(anyString());
    }

    @Test
    void copiesTheCurrentUsersPrimarySecretWithoutReadingThePassphrase() {
        GitCredential credential = credential("https://git.example.com/", GitCredentialType.SSH,
                "ciphertext", "passphrase-ciphertext");
        when(repository.findByPlatformIdAndUserIdAndId(PLATFORM_ID, USER_ID, credential.getId()))
                .thenReturn(Optional.of(credential));
        when(cipher.decrypt("ciphertext")).thenReturn("token-value");

        String secret = service().copySecret(ACTOR, credential.getId());

        assertThat(secret).isEqualTo("token-value");
        verify(cipher).decrypt("ciphertext");
        verify(cipher, never()).decrypt("passphrase-ciphertext");
    }

    @Test
    void mapsAnUnavailableEncryptionKeyWhenCopyingASecret() {
        GitCredential credential = credential("https://git.example.com/", "ciphertext");
        when(repository.findByPlatformIdAndUserIdAndId(PLATFORM_ID, USER_ID, credential.getId()))
                .thenReturn(Optional.of(credential));
        when(cipher.decrypt("ciphertext"))
                .thenThrow(new IllegalStateException("模型凭据主密钥未配置"));

        assertThatThrownBy(() -> service().copySecret(ACTOR, credential.getId()))
                .isInstanceOf(GitCredentialException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.GIT_CREDENTIAL_KEY_UNAVAILABLE);
    }

    @Test
    void rejectsCopyingAConfiguredCredentialWithoutASecret() {
        GitCredential credential = credential("https://git.example.com/", null);
        when(repository.findByPlatformIdAndUserIdAndId(PLATFORM_ID, USER_ID, credential.getId()))
                .thenReturn(Optional.of(credential));

        assertThatThrownBy(() -> service().copySecret(ACTOR, credential.getId()))
                .isInstanceOf(GitCredentialException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.GIT_CREDENTIAL_SECRET_NOT_CONFIGURED);
        verifyNoInteractions(cipher);
    }

    @Test
    void rejectsCopyingAnotherUsersCredentialAsNotFound() {
        UUID credentialId = UUID.fromString("018f2a6e-6a26-7b6e-8c50-5b1b3e65c9f0");
        when(repository.findByPlatformIdAndUserIdAndId(PLATFORM_ID, USER_ID, credentialId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().copySecret(ACTOR, credentialId))
                .isInstanceOf(GitCredentialException.class)
                .extracting("errorCode")
                .isEqualTo(ApiErrorCode.GIT_CREDENTIAL_NOT_FOUND);
        verifyNoInteractions(cipher);
    }

    private GitCredentialService service() {
        return new GitCredentialService(repository, cipher);
    }

    private GitCredential credential(String prefix, String secretCiphertext) {
        return credential(prefix, GitCredentialType.HTTPS, secretCiphertext, null);
    }

    private GitCredential credential(
            String prefix, GitCredentialType type, String secretCiphertext, String passphraseCiphertext) {
        return new GitCredential(
                PLATFORM_ID, USER_ID, prefix, type,
                "alice", secretCiphertext, passphraseCiphertext, true);
    }
}
