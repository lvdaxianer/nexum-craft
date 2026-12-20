package com.nexumcraft.platform.session.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import com.nexumcraft.platform.session.service.ConversationSessionService;
import com.nexumcraft.platform.session.service.PersonalSkillSessionSyncService;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ConversationSessionControllerTest {
    private final ConversationSessionService service = mock(ConversationSessionService.class);
    private final ConversationSessionController controller = new ConversationSessionController(
            service, mock(PersonalSkillSessionSyncService.class));

    @Test
    void listExposesStablePageMetadataForTheSessionMode() {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        ConversationSessionPageResponse page = new ConversationSessionPageResponse(
                List.of(), 2, 20, 45, 3, true);
        when(service.list(actor, null, null, null, 2, 20, "updatedAt", "desc"))
                .thenReturn(page);

        ApiResponse<ConversationSessionPageResponse> response = controller.list(
                actor, null, null, null, 2, 20, "updatedAt", "desc");

        assertThat(response.data().page()).isEqualTo(2);
        assertThat(response.data().totalElements()).isEqualTo(45);
        assertThat(response.data().hasNext()).isTrue();
    }
}
