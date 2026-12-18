package com.nexumcraft.platform.project.repository;

import java.util.List;
import java.util.UUID;

import com.nexumcraft.platform.project.domain.ProjectRepositoryConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** 项目 Git 仓库配置数据访问接口。 */
public interface ProjectRepositoryConfigurationRepository
        extends JpaRepository<ProjectRepositoryConfiguration, UUID> {
    List<ProjectRepositoryConfiguration> findByPlatformIdAndProjectIdOrderBySortOrderAscIdAsc(
            String platformId, UUID projectId);

    @Modifying
    @Query("delete from ProjectRepositoryConfiguration repository "
            + "where repository.platformId = :platformId and repository.projectId = :projectId")
    int deleteByPlatformIdAndProjectId(
            @Param("platformId") String platformId, @Param("projectId") UUID projectId);
}
