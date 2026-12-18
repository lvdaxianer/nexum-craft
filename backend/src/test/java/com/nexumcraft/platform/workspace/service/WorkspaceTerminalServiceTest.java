package com.nexumcraft.platform.workspace.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.TestIds;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import com.nexumcraft.platform.workspace.web.TerminalExecRequest;
import com.nexumcraft.platform.workspace.web.TerminalExecResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WorkspaceTerminalServiceTest {
    private static final String PLATFORM = "company-demo";

    @TempDir
    Path platformRoot;

    private WorkspaceTerminalService service;
    private WorkspaceAuditService auditService;
    private AuthenticatedUser actor;

    @BeforeEach
    void setUp() throws Exception {
        Path workspaceDir = platformRoot.resolve("uu/id01");
        Files.createDirectories(workspaceDir.resolve("references"));
        Files.createDirectories(workspaceDir.resolve("git/src"));
        Files.writeString(workspaceDir.resolve("references/需求.md"), "第一行\n第二行\n第三行\n");
        Files.writeString(workspaceDir.resolve("git/src/App.java"), "class App {}\n");

        PlatformProperties properties = new PlatformProperties();
        properties.setPlatformId(PLATFORM);
        properties.setRootDirectory(platformRoot.toString());

        WorkspaceConfiguration workspace = new WorkspaceConfiguration(
                PLATFORM, TestIds.id(1L), "主线开发", ProjectType.GIT, "develop", workspaceDir.toString(), List.of());
        WorkspaceRepository repository = mock(WorkspaceRepository.class);
        when(repository.findByPlatformIdAndId(eq(PLATFORM), eq(TestIds.id(7L)))).thenReturn(Optional.of(workspace));

        auditService = mock(WorkspaceAuditService.class);
        WorkspaceAccessPolicy accessPolicy = mock(WorkspaceAccessPolicy.class);
        when(accessPolicy.requireActiveWorkspace(TestIds.id(7L))).thenReturn(workspace);
        service = new WorkspaceTerminalService(properties, auditService, accessPolicy);
        actor = mock(AuthenticatedUser.class);
        when(accessPolicy.requireActiveWorkspace(actor, TestIds.id(7L))).thenReturn(workspace);
    }

    private TerminalExecResponse exec(String command, String cwd) {
        return service.exec(actor, TestIds.id(7L), new TerminalExecRequest(command, cwd));
    }

    @Test
    void listsDirectoriesWithAnsiColoredNames() {
        TerminalExecResponse response = exec("ls", "/");
        assertEquals(0, response.exitCode());
        assertTrue(response.output().contains("references/"));
        assertTrue(response.output().contains("git/"));
        assertTrue(response.output().contains("["));
        assertEquals("/", response.cwd());
    }

    @Test
    void cdChangesVirtualCwdAndPwdReportsIt() {
        TerminalExecResponse cd = exec("cd references", "/");
        assertEquals("/references", cd.cwd());

        TerminalExecResponse pwd = exec("pwd", cd.cwd());
        assertEquals("/references\n", pwd.output());
    }

    @Test
    void clampsDotDotAtVirtualRootInsteadOfEscaping() {
        TerminalExecResponse response = exec("cd ../../..", "/");
        assertEquals("/", response.cwd());
        assertEquals(0, response.exitCode());

        TerminalExecResponse escape = exec("cd ..", "/references");
        assertEquals("/", escape.cwd());
    }

    @Test
    void rejectsPathsThatResolveOutsideTheWorkspace() {
        TerminalExecResponse response = exec("cat /../secrets.txt", "/");
        assertEquals(1, response.exitCode());
        assertTrue(response.output().contains("✗"));
    }

    @Test
    void readsFileHeadAndTailWithinTheSandbox() {
        TerminalExecResponse head = exec("head -n 2 需求.md", "/references");
        assertEquals("第一行\n第二行\n", head.output());

        TerminalExecResponse tail = exec("tail -n 1 /references/需求.md", "/");
        assertEquals("第三行\n", tail.output());
    }

    @Test
    void rendersTreeWithDepthLimit() {
        TerminalExecResponse response = exec("tree -L 1 /", "/");
        assertTrue(response.output().contains("references/"));
        assertFalse(response.output().contains("App.java"));
    }

    @Test
    void findsFilesByGlobPattern() {
        TerminalExecResponse response = exec("find / -name *.java", "/");
        assertTrue(response.output().contains("/git/src/App.java"));
    }

    @Test
    void rejectsUnknownCommandsWithWhitelistHint() {
        TerminalExecResponse response = exec("rm -rf /", "/");
        assertEquals(127, response.exitCode());
        assertTrue(response.output().contains("白名单"));
    }

    @Test
    void rejectsRemovedUploadCommandWithWhitelistHint() {
        TerminalExecResponse response = exec("upload", "/");
        assertEquals(127, response.exitCode());
        assertTrue(response.output().contains("白名单"));
    }

    @Test
    void recordsAuditForEveryExecution() {
        exec("ls", "/");
        verify(auditService).record(any(), eq("WORKSPACE_TERMINAL_EXEC"), eq(TestIds.id(7L)), any());
    }
}
