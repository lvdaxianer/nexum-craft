package com.nexumcraft.platform.skill.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class PersonalSkillVersionServiceTest {
    private static final String PLATFORM_ID = "platform-a";
    private static final UUID USER_ID = TestIds.id(90L);

    @Mock
    private PlatformUserRepository userRepository;

    @Test
    void incrementsTheUserSkillVersionInsideTheLockedUserRecord() {
        PlatformUser user = user();
        when(userRepository.findByPlatformIdAndIdForUpdate(PLATFORM_ID, USER_ID))
                .thenReturn(Optional.of(user));

        PersonalSkillVersionService service = new PersonalSkillVersionService(userRepository);

        assertThat(service.increment(PLATFORM_ID, USER_ID)).isEqualTo(2L);
        assertThat(user.getPersonalSkillVersion()).isEqualTo(2L);
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void readsVersionWithoutTreatingAReadAsASkillMutation() {
        PlatformUser user = user();
        ReflectionTestUtils.setField(user, "personalSkillVersion", 7L);
        when(userRepository.findByPlatformIdAndId(PLATFORM_ID, USER_ID))
                .thenReturn(Optional.of(user));

        PersonalSkillVersionService service = new PersonalSkillVersionService(userRepository);

        assertThat(service.currentVersion(PLATFORM_ID, USER_ID)).isEqualTo(7L);
    }

    private PlatformUser user() {
        return new PlatformUser(PLATFORM_ID, "alice", "hash", "Alice", null, UserStatus.ENABLED);
    }
}
