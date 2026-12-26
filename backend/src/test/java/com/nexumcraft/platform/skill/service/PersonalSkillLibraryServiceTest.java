package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.skill.domain.SkillDomainException;
import com.nexumcraft.platform.skill.domain.SkillErrorCode;
import com.nexumcraft.platform.skill.domain.SkillPublicationStatus;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import com.nexumcraft.platform.skill.domain.SkillUserLibraryEntry;
import com.nexumcraft.platform.skill.repository.SkillResourceRepository;
import com.nexumcraft.platform.skill.repository.SkillUserLibraryRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

/** 验证用户个人 Skill 库的隔离和公共资源绑定规则。 */
@ExtendWith(MockitoExtension.class)
class PersonalSkillLibraryServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID USER_ID = TestIds.id(21L);

    @Mock
    private SkillResourceRepository skillRepository;

    @Mock
    private SkillUserLibraryRepository libraryRepository;
    @Mock
    private PersonalSkillVersionService versionService;

    private PersonalSkillLibraryService service;

    @BeforeEach
    void setUp() {
        service = new PersonalSkillLibraryService(skillRepository, libraryRepository, versionService);
    }

    @Test
    void shouldListOwnedAndBoundSkillsWithoutDuplicates() {
        SkillResource owned = personalSkill(USER_ID, TestIds.id(1L), "owned");
        SkillResource marketplace = publicSkill(TestIds.id(2L), "marketplace");
        when(skillRepository.findByPlatformIdAndOwnerIdAndDeletedFalse(PLATFORM_ID, USER_ID))
                .thenReturn(List.of(owned));
        when(libraryRepository.findByPlatformIdAndUserIdOrderByCreatedAtDesc(PLATFORM_ID, USER_ID))
                .thenReturn(List.of(new SkillUserLibraryEntry(PLATFORM_ID, USER_ID, marketplace)));

        List<SkillResource> result = service.list(PLATFORM_ID, USER_ID);

        assertThat(result).extracting(SkillResource::getName)
                .containsExactly("owned", "marketplace");
    }

    @Test
    void shouldAddAvailableMarketplaceSkillToPersonalLibrary() {
        SkillResource marketplace = publicSkill(TestIds.id(3L), "marketplace");
        when(skillRepository.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, marketplace.getId()))
                .thenReturn(Optional.of(marketplace));
        when(libraryRepository.findByPlatformIdAndUserIdAndSkillResourceId(
                PLATFORM_ID, USER_ID, marketplace.getId())).thenReturn(Optional.empty());

        service.add(PLATFORM_ID, USER_ID, marketplace.getId());

        verify(libraryRepository).save(any(SkillUserLibraryEntry.class));
        verify(versionService).increment(PLATFORM_ID, USER_ID);
    }

    @Test
    void shouldAdvanceVersionWhenRemovingAnExistingMarketplaceBinding() {
        SkillResource marketplace = publicSkill(TestIds.id(6L), "marketplace");
        when(skillRepository.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, marketplace.getId()))
                .thenReturn(Optional.of(marketplace));
        when(libraryRepository.findByPlatformIdAndUserIdAndSkillResourceId(
                PLATFORM_ID, USER_ID, marketplace.getId()))
                .thenReturn(Optional.of(new SkillUserLibraryEntry(PLATFORM_ID, USER_ID, marketplace)));

        service.remove(PLATFORM_ID, USER_ID, marketplace.getId());

        verify(libraryRepository).deleteByPlatformIdAndUserIdAndSkillResourceId(
                PLATFORM_ID, USER_ID, marketplace.getId());
        verify(versionService).increment(PLATFORM_ID, USER_ID);
    }

    @Test
    void shouldRejectAddingUnavailableMarketplaceSkill() {
        SkillResource offline = SkillResource.create(PLATFORM_ID, draft("offline"));
        ReflectionTestUtils.setField(offline, "id", TestIds.id(4L));
        offline.approve("reviewer");
        when(skillRepository.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, offline.getId()))
                .thenReturn(Optional.of(offline));

        assertThatThrownBy(() -> service.add(PLATFORM_ID, USER_ID, offline.getId()))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.INVALID_STATE));
        verify(libraryRepository, never()).save(any());
    }

    @Test
    void shouldHideAnotherUsersPersonalSkill() {
        UUID otherUser = TestIds.id(22L);
        SkillResource personal = personalSkill(otherUser, TestIds.id(5L), "other");
        when(skillRepository.findByPlatformIdAndIdAndDeletedFalse(PLATFORM_ID, personal.getId()))
                .thenReturn(Optional.of(personal));

        assertThatThrownBy(() -> service.add(PLATFORM_ID, USER_ID, personal.getId()))
                .isInstanceOf(SkillDomainException.class)
                .satisfies(error -> assertThat(((SkillDomainException) error).getCode())
                        .isEqualTo(SkillErrorCode.NOT_FOUND));
        verify(libraryRepository, never()).save(any());
    }

    private SkillResource personalSkill(UUID ownerId, UUID id, String name) {
        SkillResource resource = SkillResource.createPersonal(PLATFORM_ID, ownerId, draft(name));
        ReflectionTestUtils.setField(resource, "id", id);
        return resource;
    }

    private SkillResource publicSkill(UUID id, String name) {
        SkillResource resource = SkillResource.create(PLATFORM_ID, draft(name));
        ReflectionTestUtils.setField(resource, "id", id);
        resource.approve("reviewer");
        resource.enable();
        resource.publish();
        return resource;
    }

    private SkillResourceDraft draft(String name) {
        return new SkillResourceDraft(
                name, "description", "[]", "skill.zip", "skills/" + name + ".zip",
                "application/zip", 32L, "sha-" + name);
    }
}
