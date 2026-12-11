package com.nexumcraft.platform.scenario.repository;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersionSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * 场景模板版本 Skill 快照持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
public interface ScenarioTemplateVersionSkillRepository
        extends JpaRepository<ScenarioTemplateVersionSkill, UUID> {
    /**
     * 查询版本内有序 Skill 快照。
     *
     * @param versionId 模板版本标识
     * @return 按业务排序的 Skill 快照列表
     * @author lvdaxianer@yeah.net
     * @date 2026-12-11
     */
    List<ScenarioTemplateVersionSkill> findByVersionIdOrderBySortOrderAscIdAsc(UUID versionId);

    /** 批量读取版本内 Skill 快照，供版本列表统计使用。 */
    List<ScenarioTemplateVersionSkill> findByVersionIdInOrderByVersionIdAscSortOrderAscIdAsc(
            List<UUID> versionIds);
}
