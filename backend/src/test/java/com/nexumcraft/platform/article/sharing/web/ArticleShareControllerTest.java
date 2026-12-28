package com.nexumcraft.platform.article.sharing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import com.nexumcraft.platform.article.sharing.service.ArticleShareDownload;
import com.nexumcraft.platform.article.sharing.service.ArticleShareService;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.ApiResponse;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.Test;

/** 验证共享管理接口保留统一响应和分页契约。 */
class ArticleShareControllerTest {
    private final ArticleShareService service = mock(ArticleShareService.class);
    private final ArticleShareController controller = new ArticleShareController(service);

    @Test
    void listsWorkspaceSharesWithStablePageMetadata() {
        AuthenticatedUser actor = new AuthenticatedUser(
                TestIds.id(7L), "platform-1", "operator", Set.of(), Set.of());
        UUID workspaceId = UUID.randomUUID();
        ArticleSharePageResponse page = new ArticleSharePageResponse(
                List.of(new ArticleShareResponse(
                        UUID.randomUUID(), "文章", "article.md", "https://example.com/share/articles/t",
                        Instant.now().plusSeconds(60),
                        com.nexumcraft.platform.article.sharing.domain.ArticleShareStatus.ACTIVE,
                        Instant.now(), null)),
                1, 20, 1, 1, false);
        when(service.list(actor, ArticleShareScopeType.WORKSPACE_SESSION, workspaceId, 1, 20))
                .thenReturn(page);

        ApiResponse<ArticleSharePageResponse> response = controller.listWorkspace(
                actor, workspaceId, 1, 20);

        assertThat(response.data().items()).hasSize(1);
        assertThat(response.data().items().getFirst().publicUrl())
                .isEqualTo("https://example.com/share/articles/t");
    }

    @Test
    void downloadsPublishedFileWithSafeContentHeaders() {
        when(service.download("token")).thenReturn(
                new ArticleShareDownload("release\nnotes.pdf", "application/pdf", new byte[] {1, 2, 3}));

        var response = controller.publicDownload("token");

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType().toString()).isEqualTo("application/pdf");
        assertThat(response.getHeaders().getContentLength()).isEqualTo(3L);
        assertThat(response.getHeaders().getFirst("Content-Disposition"))
                .contains("attachment")
                .doesNotContain("\\n")
                .doesNotContain("\\r")
                .contains("release_notes.pdf");
        assertThat(response.getBody()).containsExactly(1, 2, 3);
    }
}
