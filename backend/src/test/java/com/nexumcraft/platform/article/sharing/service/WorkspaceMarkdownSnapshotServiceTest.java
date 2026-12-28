package com.nexumcraft.platform.article.sharing.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.common.api.ApiErrorCode;
import com.nexumcraft.platform.workspace.service.WorkspaceException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 验证工作区文章快照读取的边界和不可变性。 */
class WorkspaceMarkdownSnapshotServiceTest {
    @TempDir
    Path temp;

    private final WorkspaceMarkdownSnapshotService service = new WorkspaceMarkdownSnapshotService();

    @Test
    void snapshotsMarkdownAndDoesNotFollowLaterDiskChanges() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace"));
        Path file = root.resolve("references/design/article.md");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "# 初始内容\n", StandardCharsets.UTF_8);

        WorkspaceArticleSnapshot snapshot = service.snapshot(root, "references/design/article.md", "");
        Files.writeString(file, "# 后续内容\n", StandardCharsets.UTF_8);

        assertThat(snapshot.sourcePath()).isEqualTo("references/design/article.md");
        assertThat(snapshot.title()).isEqualTo("article");
        assertThat(snapshot.content()).isEqualTo("# 初始内容\n");
        assertThat(snapshot.contentHash()).hasSize(64);
    }

    @Test
    void rejectsTraversalAbsolutePathSymlinkBinaryInvalidUtf8AndOversizedFile() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace"));
        Path outside = temp.resolve("outside.md");
        Files.writeString(outside, "# outside", StandardCharsets.UTF_8);

        assertThatThrownBy(() -> service.snapshot(root, "../outside.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);
        assertThatThrownBy(() -> service.snapshot(root, outside.toString(), ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);
        assertThatThrownBy(() -> service.snapshot(root, "C:/outside.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);

        Path link = root.resolve("link.md");
        Files.createSymbolicLink(link, outside);
        assertThatThrownBy(() -> service.snapshot(root, "link.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);

        Path binary = root.resolve("binary.md");
        Files.write(binary, new byte[]{'#', ' ', 'x', 0});
        assertThatThrownBy(() -> service.snapshot(root, "binary.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);

        Path invalidUtf8 = root.resolve("invalid.md");
        Files.write(invalidUtf8, new byte[]{(byte) 0xC3, (byte) 0x28});
        assertThatThrownBy(() -> service.snapshot(root, "invalid.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);

        Path oversized = root.resolve("oversized.md");
        Files.write(oversized, new byte[256_001]);
        assertThatThrownBy(() -> service.snapshot(root, "oversized.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);
    }
}
