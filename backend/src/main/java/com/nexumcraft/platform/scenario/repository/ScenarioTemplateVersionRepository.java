package com.nexumcraft.platform.scenario.repository;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 场景模板版本持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public interface ScenarioTemplateVersionRepository extends JpaRepository<ScenarioTemplateVersion, UUID> {
    /**
     * 查询模板的版本历史。
     *
     * @param platformId 平台标识
     * @param templateId 模板标识
     * @return 按版本倒序排列的版本历史
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    List<ScenarioTemplateVersion> findByPlatformIdAndTemplateIdOrderByVersionDesc(
            String platformId, UUID templateId);

    /** 分页查询平台内模板版本历史。 */
    Page<ScenarioTemplateVersion> findByPlatformIdAndTemplateIdOrderByVersionDesc(
            String platformId, UUID templateId, Pageable pageable);

    /**
     * 查询模板的指定版本。
     *
     * @param platformId 平台标识
     * @param templateId 模板标识
     * @param version 模板版本号
     * @return 指定版本，找不到时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    Optional<ScenarioTemplateVersion> findByPlatformIdAndTemplateIdAndVersion(
            String platformId, UUID templateId, int version);

    /**
     * 查询模板的最新版本。
     *
     * @param platformId 平台标识
     * @param templateId 模板标识
     * @return 最新版本，找不到时为空
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    Optional<ScenarioTemplateVersion> findTopByPlatformIdAndTemplateIdOrderByVersionDesc(
            String platformId, UUID templateId);
}
