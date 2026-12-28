package com.nexumcraft.platform.scenario.repository;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import java.util.List;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.jpa.repository.JpaRepository;

/** 场景模板 Skill 快照持久化端口。 */
public interface ScenarioTemplateSkillRepository extends JpaRepository<ScenarioTemplateSkill, UUID> {
    /** 按当前模板页批量读取 Skill 快照，调用方按模板 ID 内存分组。 */
    List<ScenarioTemplateSkill> findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(
            Collection<UUID> templateIds);
    /** 按模板读取有序 Skill 快照。 */
    List<ScenarioTemplateSkill> findByTemplateIdOrderBySortOrderAscIdAsc(UUID templateId);

    /** 删除模板当前草稿的 Skill 快照。 */
    void deleteByTemplateId(UUID templateId);
}
