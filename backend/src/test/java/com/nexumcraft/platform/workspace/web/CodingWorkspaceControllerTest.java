package com.nexumcraft.platform.workspace.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.auth.PasswordEncryptionTestSupport;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.auth.repository.UserSessionRepository;
import com.nexumcraft.platform.auth.service.CaptchaCodeGenerator;
import com.nexumcraft.platform.auth.service.PasswordEncryptionService;
import com.nexumcraft.platform.model.domain.ModelCapability;
import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelConfigurationDraft;
import com.nexumcraft.platform.model.domain.ModelServiceSource;
import com.nexumcraft.platform.model.domain.ModelType;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.organization.domain.Permission;
import com.nexumcraft.platform.organization.domain.Role;
import com.nexumcraft.platform.organization.domain.RolePermission;
import com.nexumcraft.platform.organization.domain.UserRole;
import com.nexumcraft.platform.organization.repository.PermissionRepository;
import com.nexumcraft.platform.organization.repository.RolePermissionRepository;
import com.nexumcraft.platform.organization.repository.RoleRepository;
import com.nexumcraft.platform.organization.repository.UserRoleRepository;
import com.nexumcraft.platform.organization.security.MenuPermissionCatalog;
import com.nexumcraft.platform.project.domain.ProjectConfiguration;
import com.nexumcraft.platform.project.domain.ProjectType;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.workspace.domain.WorkspaceConfiguration;
import com.nexumcraft.platform.workspace.repository.WorkspaceRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.List;
import java.util.Map;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/** 验证 Coding 工作台的真实文件边界和受控终端契约。 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CodingWorkspaceControllerTest {
    private static final String PLATFORM_ID = "test-platform";
    private static final String PASSWORD = "correct-password";
    private UUID adminUserId;

    @TempDir
    static Path workspaceRoot;

    @DynamicPropertySource
    static void registerWorkspaceRoot(DynamicPropertyRegistry registry) {
        registry.add("nexum.root-directory", () -> workspaceRoot.toString());
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private PasswordEncryptionService passwordEncryptionService;

    @Autowired
    private PlatformUserRepository userRepository;

    @Autowired
    private UserSessionRepository sessionRepository;

    @Autowired
    private ModelConfigurationRepository modelRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private com.nexumcraft.platform.workspace.repository.WorkspaceTaskRepository taskRepository;

    @Autowired
    private com.nexumcraft.platform.workspace.repository.WorkspaceSnapshotRepository snapshotRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private UserRoleRepository userRoleRepository;

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @MockBean
    private CaptchaCodeGenerator captchaCodeGenerator;

    @BeforeEach
    void prepareData() throws Exception {
        org.mockito.Mockito.when(captchaCodeGenerator.generate()).thenReturn("ABCD");
        sessionRepository.deleteAll();
        snapshotRepository.deleteAll();
        taskRepository.deleteAll();
        workspaceRepository.deleteAll();
        projectRepository.deleteAll();
        modelRepository.deleteAll();
        rolePermissionRepository.deleteAll();
        userRoleRepository.deleteAll();
        userRepository.deleteAll();
        permissionRepository.deleteAll();
        roleRepository.deleteAll();
        Files.createDirectories(workspaceRoot);

        PlatformUser admin = userRepository.saveAndFlush(new PlatformUser(
                PLATFORM_ID, "admin", passwordEncoder.encode(PASSWORD), "平台管理员",
                null, UserStatus.ENABLED));
        adminUserId = admin.getId();
        Role role = roleRepository.saveAndFlush(new Role(
                PLATFORM_ID, "coding-admin", "Coding 管理员", "Coding 测试角色", false));
        Permission permission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, "platform:user:manage", "平台管理", "Coding 测试权限"));
        Permission menuPermission = permissionRepository.saveAndFlush(new Permission(
                PLATFORM_ID, MenuPermissionCatalog.PROJECTS, "项目", "项目菜单"));
        userRoleRepository.saveAndFlush(new UserRole(PLATFORM_ID, admin.getId(), role.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), permission.getId()));
        rolePermissionRepository.saveAndFlush(
                new RolePermission(PLATFORM_ID, role.getId(), menuPermission.getId()));
    }

    @Test
    void shouldReadAndSaveFilesWithinWorkspaceRoot() throws Exception {
        String token = login("admin");
        WorkspaceConfiguration workspace = saveWorkspace("coding-read-write");
        Path root = Path.of(workspace.getPath());
        Files.createDirectories(root.resolve("src"));
        Files.writeString(root.resolve("src/App.vue"), "<template>old</template>\n");

        mockMvc.perform(get("/api/v1/workspaces/{id}/coding", workspace.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.files[0].path").value("src"))
                .andExpect(jsonPath("$.data.files[1].path").value("src/App.vue"))
                .andExpect(jsonPath("$.data.files[1].content").doesNotExist())
                .andExpect(jsonPath("$.data.terminalLines").isEmpty())
                .andExpect(jsonPath("$.data.diffLines").isEmpty());

        mockMvc.perform(get("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(),
                        fileId("src/App.vue"))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.path").value("src/App.vue"))
                .andExpect(jsonPath("$.data.content").value("<template>old</template>\n"));

        mockMvc.perform(put("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(), "src-App-vue")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "path", "src/App.vue",
                                "content", "<template>new</template>\n")))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.path").value("src/App.vue"))
                .andExpect(jsonPath("$.data.content").value("<template>new</template>\n"))
                .andExpect(jsonPath("$.data.saveStatus").value("saved"));
        org.junit.jupiter.api.Assertions.assertEquals(
                "<template>new</template>\n", Files.readString(root.resolve("src/App.vue")));
    }

    @Test
    void shouldRejectPathTraversalAndUnsafeTerminalCommand() throws Exception {
        String token = login("admin");
        WorkspaceConfiguration workspace = saveWorkspace("coding-boundary");

        mockMvc.perform(put("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(), "README.md")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"path\":\"../outside.txt\",\"content\":\"blocked\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(post("/api/v1/workspaces/{id}/terminal", workspace.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"command\":\"sh -c touch /tmp/nexum-escape\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        String response = mockMvc.perform(post("/api/v1/workspaces/{id}/terminal", workspace.getId())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"command\":\"pwd\"}")
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].type").value("output"))
                .andReturn().getResponse().getContentAsString();
        org.junit.jupiter.api.Assertions.assertTrue(response.contains(workspace.getPath()));
    }

    @Test
    void shouldReadWholeWorkspaceAndHideRepositoryMetadata() throws Exception {
        String token = login("admin");
        WorkspaceConfiguration workspace = saveWorkspace("coding-tree");
        Path root = Path.of(workspace.getPath());
        Files.createDirectories(root.resolve("git/nexum-ai-test/.git"));
        Files.writeString(root.resolve("git/nexum-ai-test/README.md"), "# test\n");
        Files.write(root.resolve("git/nexum-ai-test/image.bin"), new byte[] {(byte) 0xc3, 0x28});
        Files.writeString(root.resolve("git/nexum-ai-test/.git/config"), "[core]\n");

        String response = mockMvc.perform(get("/api/v1/workspaces/{id}/coding", workspace.getId())
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.files[*].path")
                        .value(org.hamcrest.Matchers.hasItems(
                                "git", "git/nexum-ai-test", "git/nexum-ai-test/README.md",
                                "git/nexum-ai-test/image.bin")))
                .andExpect(jsonPath("$.data.files[*].path")
                        .value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem(
                                "git/nexum-ai-test/.git/config"))))
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(response)
                .contains("\"binary\":true");

        mockMvc.perform(get("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(),
                        fileId("git/nexum-ai-test/image.bin"))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        mockMvc.perform(get("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(),
                        fileId("git/nexum-ai-test"))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void shouldDeleteWorkspaceFileAndDirectoryRecursively() throws Exception {
        String token = login("admin");
        WorkspaceConfiguration workspace = saveWorkspace("coding-delete");
        Path root = Path.of(workspace.getPath());
        Files.createDirectories(root.resolve("git/nexum-ai-test"));
        Files.writeString(root.resolve("git/nexum-ai-test/README.md"), "# test\n");
        Files.writeString(root.resolve("git/nexum-ai-test/notes.txt"), "notes\n");
        String fileId = fileId("git/nexum-ai-test/README.md");
        String directoryId = fileId("git/nexum-ai-test");

        mockMvc.perform(delete("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(), fileId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted").value(true));
        org.junit.jupiter.api.Assertions.assertFalse(Files.exists(root.resolve("git/nexum-ai-test/README.md")));

        mockMvc.perform(delete("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(), directoryId)
                        .header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.deleted").value(true));
        org.junit.jupiter.api.Assertions.assertFalse(Files.exists(root.resolve("git/nexum-ai-test")));
    }

    @Test
    void shouldRejectDeletingHiddenRepositoryMetadata() throws Exception {
        String token = login("admin");
        WorkspaceConfiguration workspace = saveWorkspace("coding-hidden-delete");
        Path root = Path.of(workspace.getPath());
        Files.createDirectories(root.resolve("git/.git"));
        Files.writeString(root.resolve("git/.git/config"), "[core]\n");

        mockMvc.perform(delete("/api/v1/workspaces/{id}/files/{fileId}", workspace.getId(),
                        fileId("git/.git"))
                        .header("Authorization", bearer(token)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
        org.junit.jupiter.api.Assertions.assertTrue(Files.exists(root.resolve("git/.git/config")));
    }

    private String fileId(String path) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(path.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private WorkspaceConfiguration saveWorkspace(String name) throws Exception {
        ModelConfiguration text = modelRepository.saveAndFlush(new ModelConfiguration(
                PLATFORM_ID, new ModelConfigurationDraft(
                        "text-" + name, ModelServiceSource.COMPANY_GATEWAY, "text-" + name,
                        ModelType.TEXT_GENERATION, 65536, List.of(ModelCapability.TEXT_INPUT),
                        "文本模型", true, "http://localhost:9000/v1", ""), "[]", null));
        ModelConfiguration multimodal = modelRepository.saveAndFlush(new ModelConfiguration(
                PLATFORM_ID, new ModelConfigurationDraft(
                        "vision-" + name, ModelServiceSource.COMPANY_GATEWAY, "vision-" + name,
                        ModelType.MULTIMODAL, 65536, List.of(ModelCapability.IMAGE_INPUT),
                        "多模态模型", true, "http://localhost:9000/v1", ""), "[]", null));
        ProjectConfiguration project = projectRepository.saveAndFlush(new ProjectConfiguration(
                PLATFORM_ID, adminUserId, "project-" + name, "Coding 测试项目", ProjectType.BLANK, "空白目录",
                text.getId(), multimodal.getId()));
        Path root = workspaceRoot.resolve(PLATFORM_ID).resolve("projects")
                .resolve(project.getId().toString()).resolve(name).normalize();
        Files.createDirectories(root);
        return workspaceRepository.saveAndFlush(new WorkspaceConfiguration(
                PLATFORM_ID, project.getId(), name, ProjectType.BLANK, "无 Git 分支",
                root.toString(), List.of("coding")));
    }

    private String login(String username) throws Exception {
        String captcha = mockMvc.perform(get("/api/v1/auth/captcha"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        String captchaId = objectMapper.readTree(captcha).path("data").path("captchaId").asText();
        String body = PasswordEncryptionTestSupport.loginJson(
                passwordEncryptionService.publicKey(), username, PASSWORD, captchaId);
        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(response).path("data").path("accessToken").asText();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
