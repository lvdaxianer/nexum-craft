package com.nexumcraft.platform.session.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.session.domain.ConversationSession;
import com.nexumcraft.platform.session.domain.ConversationTag;
import com.nexumcraft.platform.session.repository.ConversationSessionRepository;
import com.nexumcraft.platform.session.repository.ConversationSessionTagRepository;
import com.nexumcraft.platform.session.repository.ConversationTagRepository;
import com.nexumcraft.platform.session.web.ConversationTagRequest;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ConversationTagServiceTest {
    private final AuthenticatedUser actor = new AuthenticatedUser(
            TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
    private final ConversationTagRepository tagRepository = mock(ConversationTagRepository.class);
    private final ConversationSessionTagRepository sessionTagRepository =
            mock(ConversationSessionTagRepository.class);
    private final ConversationSessionRepository sessionRepository =
            mock(ConversationSessionRepository.class);
    private final ConversationTagService service = new ConversationTagService(
            tagRepository, sessionTagRepository, sessionRepository);

    @Test
    void createsTagWithTrimmedName() {
        ConversationTag saved = mock(ConversationTag.class);
        when(saved.getId()).thenReturn(TestIds.id(21L));
        when(tagRepository.saveAndFlush(any(ConversationTag.class))).thenReturn(saved);

        var response = service.create(actor, new ConversationTagRequest("  代码  ", "#13a866"));

        assertThat(response.id()).isEqualTo(TestIds.id(21L));
        verify(tagRepository).saveAndFlush(any(ConversationTag.class));
    }

    @Test
    void deletingTagUnlinksAssociationsBeforeDeletingTag() {
        UUID tagId = TestIds.id(22L);
        ConversationTag tag = mock(ConversationTag.class);
        when(tag.getId()).thenReturn(tagId);
        when(tagRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), tagId))
                .thenReturn(Optional.of(tag));

        service.delete(actor, tagId);

        verify(sessionTagRepository).deleteByTagId(tagId);
        verify(tagRepository).delete(tag);
    }

    @Test
    void addingAnExistingTagBindingIsIdempotent() {
        UUID sessionId = TestIds.id(23L);
        UUID tagId = TestIds.id(24L);
        ConversationSession session = mock(ConversationSession.class);
        ConversationTag tag = mock(ConversationTag.class);
        when(session.getId()).thenReturn(sessionId);
        when(tagRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), tagId))
                .thenReturn(Optional.of(tag));
        when(sessionRepository.findByPlatformIdAndOwnerIdAndId(actor.platformId(), actor.id(), sessionId))
                .thenReturn(Optional.of(session));
        when(sessionTagRepository.findTagIdsBySessionId(sessionId)).thenReturn(Set.of(tagId));

        service.addToSession(actor, sessionId, tagId);

        verify(sessionTagRepository, never()).add(sessionId, tagId);
    }
}
