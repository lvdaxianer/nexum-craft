package com.nexumcraft.platform.scenario.repository;

import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** 场景模板 Skill 快照持久化端口。 */
public interface ScenarioTemplateSkillRepository extends JpaRepository<ScenarioTemplateSkill, UUID> {
    /** 按模板读取有序 Skill 快照。 */
    List<ScenarioTemplateSkill> findByTemplateIdOrderBySortOrderAscIdAsc(UUID templateId);

    /** 删除模板当前草稿的 Skill 快照。 */
    void deleteByTemplateId(UUID templateId);
}
