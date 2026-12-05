package com.nexumcraft.platform.project.repository;

import com.nexumcraft.platform.project.domain.ProjectProvisioning;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 项目初始化 Saga 持久化接口。 */
public interface ProjectProvisioningRepository extends JpaRepository<ProjectProvisioning, Long> {
    Optional<ProjectProvisioning> findByPlatformIdAndIdempotencyKey(String platformId, String idempotencyKey);

    Optional<ProjectProvisioning> findTopByPlatformIdAndProjectIdOrderByIdDesc(String platformId, Long projectId);
}
