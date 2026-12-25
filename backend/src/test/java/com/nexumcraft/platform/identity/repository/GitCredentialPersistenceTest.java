package com.nexumcraft.platform.identity.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.identity.domain.GitCredential;
import com.nexumcraft.platform.identity.domain.GitCredentialType;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

/** 验证 Git 凭据表的用户隔离和密文持久化。 */
@DataJpaTest
@ActiveProfiles("test")
class GitCredentialPersistenceTest {
    private static final String PLATFORM_ID = "git-credential-persistence-platform";

    @Autowired
    private GitCredentialRepository repository;

    @Autowired
    private PlatformUserRepository userRepository;

    private UUID userId;

    @BeforeEach
    void prepareUser() {
        PlatformUser user = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "alice", "hash", "Alice", null, UserStatus.ENABLED));
        userId = user.getId();
    }

    @Test
    void persistsEncryptedSecretsAndFiltersByPlatformAndUser() {
        GitCredential credential = repository.saveAndFlush(new GitCredential(
                PLATFORM_ID, userId, "https://git.example.com/", GitCredentialType.HTTPS,
                "alice", "v1:encrypted-token", null, true));

        assertThat(repository.findByPlatformIdAndUserIdOrderByUpdatedAtDesc(
                PLATFORM_ID, userId)).extracting(GitCredential::getSecretCiphertext)
                .containsExactly("v1:encrypted-token");
        assertThat(repository.findByPlatformIdAndUserIdAndId(
                PLATFORM_ID, UUID.randomUUID(), credential.getId())).isEmpty();
    }
}
