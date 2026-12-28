package com.nexumcraft.platform.article.sharing.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.article.sharing.service.ArticleShareRuntimeCallbackService;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** 验证 Runtime 内部共享回调保留 URL 响应契约。 */
class ArticleShareRuntimeCallbackControllerTest {
    @Test
    void createsShareFromRuntimeSessionIdentity() {
        ArticleShareRuntimeCallbackService service = mock(ArticleShareRuntimeCallbackService.class);
        ArticleShareRuntimeCallbackController controller = new ArticleShareRuntimeCallbackController(service);
        ArticleShareResponse expected = new ArticleShareResponse(
                UUID.randomUUID(), "文章", "article.md", "https://example.com/share/articles/t",
                Instant.now().plusSeconds(60),
                com.nexumcraft.platform.article.sharing.domain.ArticleShareStatus.ACTIVE,
                Instant.now(), null);
        when(service.create("Bearer runtime-token", "runtime-session-1", "request-1",
                new ArticleShareCreateRequest("article.md", "文章")))
                .thenReturn(expected);

        var response = controller.create(
                "Bearer runtime-token", "runtime-session-1", "request-1",
                new ArticleShareCreateRequest("article.md", "文章"));

        assertThat(response.getStatusCode().value()).isEqualTo(201);
        assertThat(response.getBody().data().publicUrl())
                .isEqualTo("https://example.com/share/articles/t");
    }
}
