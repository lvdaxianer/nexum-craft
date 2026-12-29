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
    void snapshotsPlainTextFilesWithoutRestrictingTheExtensionToMarkdown() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace-text"));
        Path file = root.resolve("notes/release.properties");
        Files.createDirectories(file.getParent());
        Files.writeString(file, "release=1.3.4\n", StandardCharsets.UTF_8);

        WorkspaceArticleSnapshot snapshot = service.snapshot(root, "notes/release.properties", "");

        assertThat(snapshot.sourcePath()).isEqualTo("notes/release.properties");
        assertThat(snapshot.title()).isEqualTo("release");
        assertThat(snapshot.content()).isEqualTo("release=1.3.4\n");
    }

    @Test
    void snapshotsBinaryFilesAsBase64WhileKeepingOriginalSizeAndType() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace-binary"));
        Path file = root.resolve("reports/archive.bin");
        Files.createDirectories(file.getParent());
        Files.write(file, new byte[] {0, 1, 2, 3});

        WorkspaceArticleSnapshot snapshot = service.snapshot(root, "reports/archive.bin", "");

        assertThat(snapshot.content()).isEqualTo("AAECAw==");
        assertThat(snapshot.byteSize()).isEqualTo(4);
        assertThat(snapshot.fileName()).isEqualTo("archive.bin");
        assertThat(snapshot.previewKind()).isEqualTo("BINARY");
        assertThat(snapshot.contentEncoding()).isEqualTo("BASE64");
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

        Files.createDirectories(root.resolve("artifacts"));
        assertThatThrownBy(() -> service.snapshot(root, "artifacts", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);

        Path link = root.resolve("link.md");
        Files.createSymbolicLink(link, outside);
        assertThatThrownBy(() -> service.snapshot(root, "link.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_PATH_INVALID);

        Path oversized = root.resolve("oversized.md");
        Files.write(oversized, new byte[WorkspaceMarkdownSnapshotService.MAX_SNAPSHOT_BYTES + 1]);
        assertThatThrownBy(() -> service.snapshot(root, "oversized.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_CONTENT_INVALID);
    }

    @Test
    void classifiesNonBinaryFilesWithoutKnownExtensionsAsTextAndKeepsUndecodableBytesAsBinary() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace-types"));
        Files.writeString(root.resolve("Dockerfile"), "FROM eclipse-temurin:21-jre\n", StandardCharsets.UTF_8);
        Files.writeString(root.resolve("pom.xml"), "<project>\n  <artifactId>demo</artifactId>\n</project>\n", StandardCharsets.UTF_8);
        Files.writeString(root.resolve("script.customlang"), "print('hello')\n", StandardCharsets.UTF_8);

        var dockerfile = service.snapshot(root, "Dockerfile", "");
        assertThat(dockerfile.previewKind()).isEqualTo("TEXT");
        assertThat(dockerfile.contentEncoding()).isEqualTo("UTF8");
        assertThat(dockerfile.content()).contains("FROM");

        var pom = service.snapshot(root, "pom.xml", "");
        assertThat(pom.previewKind()).isEqualTo("TEXT");
        assertThat(pom.contentType()).isEqualTo("application/xml");

        assertThat(service.snapshot(root, "script.customlang", "").previewKind()).isEqualTo("TEXT");

        Path binaryNamedText = root.resolve("binary.txt");
        byte[] binaryBytes = new byte[] {'x', 0, (byte) 0xFF, 1};
        Files.write(binaryNamedText, binaryBytes);
        var binary = service.snapshot(root, "binary.txt", "");
        assertThat(binary.previewKind()).isEqualTo("BINARY");
        assertThat(binary.contentEncoding()).isEqualTo("BASE64");
        assertThat(binary.content()).isEqualTo(java.util.Base64.getEncoder().encodeToString(binaryBytes));
    }

    @Test
    void supportsUtf16BomTextPreviewWhilePreservingOriginalDownloadBytes() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace-utf16"));
        byte[] body = "你好，Nexum\n".getBytes(StandardCharsets.UTF_16LE);
        byte[] utf16 = new byte[body.length + 2];
        utf16[0] = (byte) 0xFF;
        utf16[1] = (byte) 0xFE;
        System.arraycopy(body, 0, utf16, 2, body.length);
        Files.write(root.resolve("utf16.txt"), utf16);

        var snapshot = service.snapshot(root, "utf16.txt", "");

        assertThat(snapshot.previewKind()).isEqualTo("TEXT");
        assertThat(snapshot.contentEncoding()).isEqualTo("BASE64");
        assertThat(java.util.Base64.getDecoder().decode(snapshot.content())).containsExactly(utf16);
        assertThat(snapshot.byteSize()).isEqualTo(utf16.length);
    }

    @Test
    void acceptsLargeOfficeSnapshotsAboveLegacyLimit() throws Exception {
        Path root = Files.createDirectories(temp.resolve("workspace-large-pdf"));
        byte[] pdf = new byte[600_000];
        System.arraycopy("%PDF-1.7\n".getBytes(StandardCharsets.US_ASCII), 0, pdf, 0, 9);
        Files.write(root.resolve("manual.pdf"), pdf);

        var snapshot = service.snapshot(root, "manual.pdf", "");

        assertThat(snapshot.previewKind()).isEqualTo("PDF");
        assertThat(snapshot.byteSize()).isEqualTo(pdf.length);
        assertThat(snapshot.contentEncoding()).isEqualTo("BASE64");
    }

    @Test
    void reportsUnavailableWorkspaceRootSeparatelyFromInvalidRelativePath() throws Exception {
        Path missingRoot = temp.resolve("missing-workspace");

        assertThatThrownBy(() -> service.snapshot(missingRoot, "artifacts/a.md", ""))
                .isInstanceOf(WorkspaceException.class)
                .extracting(exception -> ((WorkspaceException) exception).getErrorCode())
                .isEqualTo(ApiErrorCode.ARTICLE_SHARE_WORKSPACE_UNAVAILABLE);
    }
}
