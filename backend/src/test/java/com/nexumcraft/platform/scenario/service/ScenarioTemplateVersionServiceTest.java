package com.nexumcraft.platform.scenario.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.prompt.domain.PromptResource;
import com.nexumcraft.platform.prompt.domain.PromptVersion;
import com.nexumcraft.platform.prompt.repository.PromptResourceRepository;
import com.nexumcraft.platform.prompt.repository.PromptVersionRepository;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplate;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateSkill;
import com.nexumcraft.platform.scenario.domain.ScenarioTemplateVersion;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateSkillRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionRepository;
import com.nexumcraft.platform.scenario.repository.ScenarioTemplateVersionSkillRepository;
import com.nexumcraft.platform.scenario.web.ScenarioTemplatePublicationRequest;
import com.nexumcraft.platform.scenario.web.ScenarioTemplateResponse;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillResourceVersionRepository;
import com.nexumcraft.platform.skill.service.SkillFileStorage;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/**
 * 固化场景模板发布生成不可变版本的领域服务规则。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-11
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScenarioTemplateVersionServiceTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final UUID TEMPLATE_ID = UUID.fromString("00000000-0000-0000-0000-000000000081");
    private static final UUID PROMPT_ID = UUID.fromString("00000000-0000-0000-0000-000000000071");
    private static final UUID PROMPT_VERSION_ID = UUID.fromString("00000000-0000-0000-0000-000000000072");

    @Mock
    private ScenarioTemplateRepository templateRepository;
    @Mock
    private ScenarioTemplateSkillRepository templateSkillRepository;
    @Mock
    private ScenarioTemplateVersionRepository versionRepository;
    @Mock
    private ScenarioTemplateVersionSkillRepository versionSkillRepository;
    @Mock
    private PromptResourceRepository promptRepository;
    @Mock
    private PromptVersionRepository promptVersionRepository;
    @Mock
    private SkillResourceRepository skillRepository;
    @Mock
    private SkillResourceVersionRepository skillVersionRepository;
    @Mock
    private SkillFileStorage skillFileStorage;

    private ScenarioTemplateService service;
    private ScenarioTemplate template;
    private PromptResource prompt;
    private PromptVersion promptVersion;

    @BeforeEach
    void setUp() {
        service = new ScenarioTemplateService(
                new ScenarioTemplateRepositories(templateRepository, templateSkillRepository,
                        versionRepository, versionSkillRepository),
                new ScenarioTemplateSourceRepositories(promptRepository, promptVersionRepository,
                        skillRepository, skillVersionRepository),
                skillFileStorage,
                new ScenarioTemplateVersionService(
                        new ScenarioTemplateRepositories(templateRepository, templateSkillRepository,
                                versionRepository, versionSkillRepository),
                        new ScenarioTemplateSourceRepositories(promptRepository, promptVersionRepository,
                                skillRepository, skillVersionRepository)));
        template = ScenarioTemplate.create(PLATFORM_ID, "前端研发", "🧩", "研发场景",
                PROMPT_ID, PROMPT_VERSION_ID, "旧正文");
        ReflectionTestUtils.setField(template, "id", TEMPLATE_ID);
        template.approve("reviewer");
        template.enable();
        prompt = org.mockito.Mockito.mock(PromptResource.class);
        promptVersion = org.mockito.Mockito.mock(PromptVersion.class);
        when(prompt.getId()).thenReturn(PROMPT_ID);
        when(prompt.getReviewStatus()).thenReturn(com.nexumcraft.platform.skill.domain.SkillReviewStatus.APPROVED);
        when(prompt.getPublicationStatus()).thenReturn(com.nexumcraft.platform.skill.domain.SkillPublicationStatus.PUBLIC);
        when(prompt.isEnabled()).thenReturn(true);
        when(prompt.getCurrentVersion()).thenReturn(3);
        when(promptVersion.getId()).thenReturn(PROMPT_VERSION_ID);
        when(promptVersion.getVersion()).thenReturn(3);
        when(promptVersion.getContent()).thenReturn("新正文");
        when(templateRepository.findByPlatformIdAndIdAndDeletedFalseForUpdate(PLATFORM_ID, TEMPLATE_ID))
                .thenReturn(Optional.of(template));
        when(promptRepository.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, PROMPT_ID))
                .thenReturn(Optional.of(prompt));
        when(promptVersionRepository.findByPromptIdAndVersion(PROMPT_ID, 3))
                .thenReturn(Optional.of(promptVersion));
        when(templateSkillRepository.findByTemplateIdOrderBySortOrderAscIdAsc(TEMPLATE_ID))
                .thenReturn(List.of());
        when(versionRepository.findTopByPlatformIdAndTemplateIdOrderByVersionDesc(PLATFORM_ID, TEMPLATE_ID))
                .thenReturn(Optional.empty());
        when(versionRepository.saveAndFlush(any(ScenarioTemplateVersion.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(templateRepository.saveAndFlush(any(ScenarioTemplate.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void shouldCreateVersionOneOnFirstPublication() {
        ScenarioTemplateResponse response = service.setPublication(
                PLATFORM_ID, TEMPLATE_ID, new ScenarioTemplatePublicationRequest(true, 0), "admin");

        assertThat(response.publishedVersion()).isEqualTo(1);
        assertThat(template.getPublishedVersion()).isEqualTo(1);
        verify(versionRepository).saveAndFlush(any(ScenarioTemplateVersion.class));
    }

    @Test
    void shouldNotCreateVersionWhenUnpublishing() {
        template.publish();
        ScenarioTemplateResponse response = service.setPublication(
                PLATFORM_ID, TEMPLATE_ID, new ScenarioTemplatePublicationRequest(false, 0), "admin");

        assertThat(response.publishedVersion()).isEqualTo(0);
        verify(versionRepository, org.mockito.Mockito.never()).saveAndFlush(any());
    }

    @Test
    void shouldReuseVersionWhenPublishingUnchangedDraft() {
        AtomicReference<ScenarioTemplateVersion> latest = new AtomicReference<>();
        when(versionRepository.findTopByPlatformIdAndTemplateIdOrderByVersionDesc(PLATFORM_ID, TEMPLATE_ID))
                .thenAnswer(invocation -> Optional.ofNullable(latest.get()));
        when(versionRepository.saveAndFlush(any(ScenarioTemplateVersion.class))).thenAnswer(invocation -> {
            ScenarioTemplateVersion version = invocation.getArgument(0);
            latest.set(version);
            return version;
        });

        service.setPublication(PLATFORM_ID, TEMPLATE_ID,
                new ScenarioTemplatePublicationRequest(true, 0), "admin");
        ScenarioTemplateResponse response = service.setPublication(PLATFORM_ID, TEMPLATE_ID,
                new ScenarioTemplatePublicationRequest(true, 0), "admin");

        assertThat(response.publishedVersion()).isEqualTo(1);
        verify(versionRepository).saveAndFlush(any(ScenarioTemplateVersion.class));
    }

    @Test
    void shouldNotProbeObjectStorageWhenListingPublishedTemplateOptions() {
        UUID skillId = UUID.fromString("00000000-0000-0000-0000-000000000091");
        SkillResource skill = SkillResource.create(PLATFORM_ID, new SkillResourceDraft(
                "system-design", "description", "[]", "skill.zip", "skills/missing.zip",
                "application/zip", 32L, "sha256"));
        ReflectionTestUtils.setField(skill, "id", skillId);
        skill.approve("reviewer");
        skill.enable();
        skill.publish();
        ScenarioTemplateSkill snapshot = ScenarioTemplateSkill.create(
                TEMPLATE_ID, skillId, 1L, "system-design", "skills/missing.zip", 0);

        when(templateRepository.findByPlatformIdAndEnabledTrueAndPublicationStatusAndDeletedFalseOrderByIdDesc(
                PLATFORM_ID, SkillPublicationStatus.PUBLIC)).thenReturn(List.of(template));
        when(templateSkillRepository.findByTemplateIdInOrderByTemplateIdAscSortOrderAscIdAsc(
                List.of(TEMPLATE_ID)))
                .thenReturn(List.of(snapshot));
        when(skillRepository.findByPlatformIdAndIdInAndDeletedFalse(PLATFORM_ID, Set.of(skillId)))
                .thenReturn(List.of(skill));
        when(promptRepository.findByPlatformIdAndIdInAndDeletedFalse(
                PLATFORM_ID, Set.of(template.getPromptId()))).thenReturn(List.of(prompt));
        when(promptVersionRepository.findAllById(Set.of(template.getPromptVersionId())))
                .thenReturn(List.of(promptVersion));

        ScenarioTemplateResponse response = service.listOptions(PLATFORM_ID).get(0);

        assertThat(response.available()).isTrue();
        assertThat(response.unavailableReason()).isNull();
        verify(skillFileStorage, org.mockito.Mockito.never()).exists(any());
    }
}
