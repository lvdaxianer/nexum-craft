package com.nexumcraft.platform.session.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.session.domain.SessionBinding;
import org.junit.jupiter.api.Test;

class SessionBindingControllerTest {
    @Test
    void createsAStableSessionRouteAndPreservesRecoveryPosition() {
        SessionBinding binding = new SessionBinding(
                "platform", TestIds.id(7L), TestIds.id(9L), ProjectScenario.QA, "qa-session-1",
                TestIds.id(11L), TestIds.id(13L), "{\"text\":{}}", 42L);
        binding.recordPersonalSkillVersion(3L);

        SessionBindingResponse response = SessionBindingResponse.from(binding);

        assertEquals("qa", response.scenario());
        assertEquals(42L, response.lastEventSequence());
        assertEquals(3L, response.personalSkillVersion());
        assertEquals("ACTIVE", response.status());
        assertEquals("/projects/" + TestIds.id(7L) + "/workspaces/" + TestIds.id(9L) + "/session",
                response.sessionRoute());
    }
}
