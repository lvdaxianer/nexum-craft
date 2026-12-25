package com.nexumcraft.platform.identity.web;

import com.nexumcraft.platform.identity.domain.GitCredential;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import java.time.Instant;
import java.util.UUID;

/** Git 凭据脱敏摘要，绝不返回私钥、Token 或 Passphrase。 */
public record GitCredentialResponse(
        UUID id,
        String matchPrefix,
        GitCredentialType type,
        String username,
        boolean enabled,
        boolean secretConfigured,
        boolean passphraseConfigured,
        Instant updatedAt) {
    public static GitCredentialResponse from(GitCredential credential) {
        return new GitCredentialResponse(
                credential.getId(), credential.getMatchPrefix(), credential.getType(),
                credential.getUsername(), credential.isEnabled(),
                credential.getSecretCiphertext() != null,
                credential.getPassphraseCiphertext() != null,
                credential.getUpdatedAt());
    }
}
