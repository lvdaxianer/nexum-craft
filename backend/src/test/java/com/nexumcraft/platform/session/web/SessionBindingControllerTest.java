package com.nexumcraft.platform.session.web;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.nexumcraft.platform.project.domain.ProjectScenario;
import com.nexumcraft.platform.session.domain.SessionBinding;
import org.junit.jupiter.api.Test;

class SessionBindingControllerTest {
    @Test
    void createsAStableSessionRouteAndPreservesRecoveryPosition() {
        SessionBinding binding = new SessionBinding(
                "platform", 7L, 9L, ProjectScenario.QA, "qa-session-1",
                11L, 13L, "{\"text\":{}}", 42L);

        SessionBindingResponse response = SessionBindingResponse.from(binding);

        assertEquals("qa", response.scenario());
        assertEquals(42L, response.lastEventSequence());
        assertEquals("ACTIVE", response.status());
        assertEquals("/projects/7/workspaces/9/session", response.sessionRoute());
    }
}
