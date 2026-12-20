package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.skill.domain.SkillResource;
import com.nexumcraft.platform.skill.domain.SkillResourceDraft;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

/** 验证个人 Skill 集合指纹与列表顺序无关，并随版本内容变化。 */
class PersonalSkillFingerprintServiceTest {
    @Test
    void shouldBeOrderIndependentAndUseCurrentVersionContent() {
        SkillResource first = resource(TestIds.id(1L), "first", "sha-first");
        SkillResource second = resource(TestIds.id(2L), "second", "sha-second");
        PersonalSkillFingerprintService service = new PersonalSkillFingerprintService();

        String forward = service.calculate(List.of(first, second));
        String reverse = service.calculate(List.of(second, first));

        assertThat(forward).isEqualTo(reverse).hasSize(64);
        ReflectionTestUtils.setField(second, "sha256", "sha-second-v2");
        assertThat(service.calculate(List.of(first, second))).isNotEqualTo(forward);
    }

    @Test
    void shouldReturnStableFingerprintForEmptyCollection() {
        PersonalSkillFingerprintService service = new PersonalSkillFingerprintService();

        assertThat(service.calculate(List.of()))
                .isEqualTo(service.calculate(List.of()))
                .hasSize(64);
    }

    private SkillResource resource(UUID id, String name, String sha256) {
        SkillResource resource = SkillResource.createPersonal(
                "platform-a", TestIds.id(21L), new SkillResourceDraft(
                        name, "description", "[]", "skill.zip", "skills/" + name + ".zip",
                        "application/zip", 32L, sha256));
        ReflectionTestUtils.setField(resource, "id", id);
        return resource;
    }
}
