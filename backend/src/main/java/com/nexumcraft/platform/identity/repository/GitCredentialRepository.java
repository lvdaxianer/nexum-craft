package com.nexumcraft.platform.identity.repository;

import com.nexumcraft.platform.identity.domain.GitCredential;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 用户级 Git 凭据数据访问接口。 */
public interface GitCredentialRepository extends JpaRepository<GitCredential, UUID> {
    List<GitCredential> findByPlatformIdAndUserIdOrderByUpdatedAtDesc(
            String platformId, UUID userId);

    List<GitCredential> findByPlatformIdAndUserIdAndEnabledTrue(
            String platformId, UUID userId);

    Optional<GitCredential> findByPlatformIdAndUserIdAndId(
            String platformId, UUID userId, UUID id);
}
