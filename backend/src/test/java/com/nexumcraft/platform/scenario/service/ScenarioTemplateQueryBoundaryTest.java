package com.nexumcraft.platform.scenario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillReviewStatus;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;

class ScenarioTemplateQueryBoundaryTest {
    private final ScenarioTemplateRepository templateRepository = mock(ScenarioTemplateRepository.class);
    private final ScenarioTemplateSkillRepository templateSkillRepository = mock(ScenarioTemplateSkillRepository.class);
    private final PromptResourceRepository promptRepository = mock(PromptResourceRepository.class);
    private final PromptVersionRepository promptVersionRepository = mock(PromptVersionRepository.class);
    private final SkillResourceRepository skillRepository = mock(SkillResourceRepository.class);
    private final SkillResourceVersionRepository skillVersionRepository = mock(SkillResourceVersionRepository.class);
    private final SkillFileStorage skillFileStorage = mock(SkillFileStorage.class);
    private final ScenarioTemplateVersionService versionService = mock(ScenarioTemplateVersionService.class);
    private final ScenarioTemplateService service = new ScenarioTemplateService(
            new ScenarioTemplateRepositories(templateRepository, templateSkillRepository,
                    mock(com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionRepository.class),
                    mock(com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionSkillRepository.class)),
            new ScenarioTemplateSourceRepositories(promptRepository, promptVersionRepository,
                    skillRepository, skillVersionRepository), skillFileStorage, versionService);

    @Test
    void emptyTemplatePageDoesNotReadAssociationsOrStorage() {
        when(templateRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(
                eq("platform-a"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 20), 0));

        var result = service.list("platform-a", 1, 20);

        assertThat(result.items()).isEmpty();
        verifyNoInteractions(templateSkillRepository, promptRepository, promptVersionRepository,
                skillRepository, skillFileStorage);
    }

    @Test
    void assemblesTemplateCardsWithFixedBatchReadsAndNoStorageCalls() {
        UUID firstId = TestIds.id(201L);
        UUID secondId = TestIds.id(202L);
        UUID promptId = TestIds.id(203L);
        UUID promptVersionId = TestIds.id(204L);
        UUID skillId = TestIds.id(205L);
        ScenarioTemplate first = template(firstId, promptId, promptVersionId);
        ScenarioTemplate second = template(secondId, promptId, promptVersionId);
        ScenarioTemplateSkill relation = mock(ScenarioTemplateSkill.class);
        PromptResource prompt = mock(PromptResource.class);
        PromptVersion promptVersion = mock(PromptVersion.class);
        SkillResource skill = mock(SkillResource.class);
        when(relation.getTemplateId()).thenReturn(firstId);
        when(relation.getSkillId()).thenReturn(skillId);
        when(relation.getObjectKey()).thenReturn("skills/review.zip");
        when(prompt.getId()).thenReturn(promptId);
        when(prompt.isEnabled()).thenReturn(true);
        when(prompt.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(prompt.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(promptVersion.getId()).thenReturn(promptVersionId);
        when(promptVersion.getVersion()).thenReturn(3);
        when(skill.getId()).thenReturn(skillId);
        when(skill.isEnabled()).thenReturn(true);
        when(skill.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(skill.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(templateRepository.findByPlatformIdAndDeletedFalseOrderByIdDesc(
                eq("platform-a"), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(first, second), PageRequest.of(0, 20), 2));
        when(templateSkillRepository.findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(
                List.of(firstId, secondId))).thenReturn(List.of(relation));
        when(promptRepository.findByPlatformIdAndIdInAndDeletedFalse(
                "platform-a", Set.of(promptId))).thenReturn(List.of(prompt));
        when(promptVersionRepository.findAllById(Set.of(promptVersionId)))
                .thenReturn(List.of(promptVersion));
        when(skillRepository.findByPlatformIdAndIdInAndDeletedFalse(
                "platform-a", Set.of(skillId))).thenReturn(List.of(skill));

        var result = service.list("platform-a", 1, 20);

        assertThat(result.items()).hasSize(2);
        assertThat(result.items().get(0).skillCount()).isEqualTo(1);
        assertThat(result.items().get(1).skillCount()).isZero();
        assertThat(result.items().get(0).promptVersion()).isEqualTo(3);
        verify(skillFileStorage, never()).exists(any());
    }

    @Test
    void assemblesTemplateOptionsWithFixedBatchReads() {
        UUID firstId = TestIds.id(211L);
        UUID secondId = TestIds.id(212L);
        UUID promptId = TestIds.id(213L);
        UUID promptVersionId = TestIds.id(214L);
        UUID skillId = TestIds.id(215L);
        ScenarioTemplate first = template(firstId, promptId, promptVersionId);
        ScenarioTemplate second = template(secondId, promptId, promptVersionId);
        ScenarioTemplateSkill relation = mock(ScenarioTemplateSkill.class);
        PromptResource prompt = mock(PromptResource.class);
        PromptVersion promptVersion = mock(PromptVersion.class);
        SkillResource skill = mock(SkillResource.class);
        when(relation.getTemplateId()).thenReturn(firstId);
        when(relation.getSkillId()).thenReturn(skillId);
        when(relation.getObjectKey()).thenReturn("skills/review.zip");
        when(prompt.getId()).thenReturn(promptId);
        when(prompt.isEnabled()).thenReturn(true);
        when(prompt.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(prompt.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(promptVersion.getId()).thenReturn(promptVersionId);
        when(promptVersion.getVersion()).thenReturn(3);
        when(skill.getId()).thenReturn(skillId);
        when(skill.isEnabled()).thenReturn(true);
        when(skill.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(skill.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(templateRepository
                .findByPlatformIdAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                        "platform-a", SkillPublicationStatus.PUBLIC))
                .thenReturn(List.of(first, second));
        when(templateSkillRepository.findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(
                List.of(firstId, secondId))).thenReturn(List.of(relation));
        when(promptRepository.findByPlatformIdAndIdInAndDeletedFalse(
                "platform-a", Set.of(promptId))).thenReturn(List.of(prompt));
        when(promptVersionRepository.findAllById(Set.of(promptVersionId)))
                .thenReturn(List.of(promptVersion));
        when(skillRepository.findByPlatformIdAndIdInAndDeletedFalse(
                "platform-a", Set.of(skillId))).thenReturn(List.of(skill));

        var result = service.listOptions("platform-a");

        assertThat(result).hasSize(2);
        assertThat(result.get(0).promptVersion()).isEqualTo(3);
        verify(templateSkillRepository).findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(
                List.of(firstId, secondId));
        verify(templateSkillRepository, never()).findByTemplateIdOrderBySortOrderAscIdAsc(any());
        verify(promptVersionRepository, never()).findById(any());
        verify(skillFileStorage, never()).exists(any());
    }

    private ScenarioTemplate template(UUID id, UUID promptId, UUID promptVersionId) {
        ScenarioTemplate template = mock(ScenarioTemplate.class);
        when(template.getId()).thenReturn(id);
        when(template.getName()).thenReturn("交付模板");
        when(template.getIcon()).thenReturn("✦");
        when(template.getDescription()).thenReturn("模板说明");
        when(template.getPromptId()).thenReturn(promptId);
        when(template.getPromptVersionId()).thenReturn(promptVersionId);
        when(template.getReviewStatus()).thenReturn(SkillReviewStatus.APPROVED);
        when(template.getPublicationStatus()).thenReturn(SkillPublicationStatus.PUBLIC);
        when(template.isEnabled()).thenReturn(true);
        when(template.getLockVersion()).thenReturn(1L);
        when(template.getPublishedVersion()).thenReturn(1);
        return template;
    }
}
