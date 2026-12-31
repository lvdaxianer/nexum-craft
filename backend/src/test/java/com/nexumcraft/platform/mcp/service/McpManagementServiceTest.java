package com.nexumcraft.platform.mcp.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.audit.service.AuditLogWriter;
import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.mcp.domain.McpConfig;
import com.nexumcraft.platform.mcp.domain.McpResource;
import com.nexumcraft.platform.mcp.domain.McpResourceDraft;
import com.nexumcraft.platform.mcp.domain.McpResourceVersion;
import com.nexumcraft.platform.mcp.domain.McpTransportType;
import com.nexumcraft.platform.mcp.repository.McpPlatformRevisionRepository;
import com.nexumcraft.platform.mcp.repository.McpResourceRepository;
import com.nexumcraft.platform.mcp.repository.McpResourceVersionRepository;
import com.nexumcraft.platform.mcp.web.McpReviewDecision;
import com.nexumcraft.platform.mcp.web.McpReviewRequest;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * MCP 管理服务的平台范围和审核闭环测试。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-31
 */
@ExtendWith(MockitoExtension.class)
class McpManagementServiceTest {
    @Mock private McpResourceRepository resourceRepository;
    @Mock private McpResourceVersionRepository versionRepository;
    @Mock private McpPlatformRevisionRepository revisionRepository;
    @Mock private AuditLogWriter auditLogWriter;

    private McpManagementService service;
    private AuthenticatedUser actor;
    private UUID resourceId;

    /** 准备 MCP 管理服务和平台主体。 */
    @BeforeEach
    void setUp() throws Exception {
        service = new McpManagementService(resourceRepository, versionRepository,
                revisionRepository, new McpConfigValidator(), new ObjectMapper(), auditLogWriter);
        actor = new AuthenticatedUser(UUID.randomUUID(), "platform-a", "admin", Set.of(), Set.of());
        resourceId = UUID.randomUUID();
    }

    /** 审核通过会自动启用资源，并推进平台 revision。 */
    @Test
    void approveMakesResourceGloballyActive() throws Exception {
        McpResource resource = resource();
        McpResourceVersion version = version(resource);
        when(resourceRepository.findByPlatformIdAndIdForUpdate("platform-a", resourceId))
                .thenReturn(Optional.of(resource));
        when(versionRepository.findByResourceIdAndVersion(null, 1L))
                .thenReturn(Optional.of(version));
        when(revisionRepository.findByPlatformId("platform-a")).thenReturn(Optional.empty());

        service.review(actor, resourceId, new McpReviewRequest(
                McpReviewDecision.APPROVE, null, 0));

        assertEquals(com.nexumcraft.platform.mcp.domain.McpReviewStatus.APPROVED,
                resource.getReviewStatus());
        assertTrue(resource.isEnabled());
        verify(revisionRepository).saveAndFlush(any());
    }

    /** 跨平台资源 ID 读取不到时必须按未找到处理。 */
    @Test
    void usesActorPlatformWhenLoadingResource() {
        when(resourceRepository.findByPlatformIdAndIdForUpdate("platform-a", resourceId))
                .thenReturn(Optional.empty());

        org.junit.jupiter.api.Assertions.assertThrows(
                com.nexumcraft.platform.mcp.domain.McpDomainException.class,
                () -> service.review(actor, resourceId,
                        new McpReviewRequest(McpReviewDecision.APPROVE, null, 0)));
    }

    /**
     * 重新上传已删除资源时复用逻辑资源并创建新的待审核版本。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void reuploadRestoresDeletedResourceInsteadOfCreatingDuplicateName() {
        McpResource resource = resource();
        resource.approve("reviewer");
        resource.disable();
        resource.delete();
        McpResourceVersion previousVersion = version(resource);
        when(resourceRepository.findByPlatformIdAndNormalizedNameForUpdate(
                "platform-a", "weather")).thenReturn(Optional.of(resource));
        when(versionRepository.countByResourceId(null)).thenReturn(1L);
        when(versionRepository.findByResourceIdOrderByVersionDesc(null))
                .thenReturn(List.of(previousVersion));
        when(revisionRepository.findByPlatformId("platform-a")).thenReturn(Optional.empty());
        when(resourceRepository.saveAndFlush(any(McpResource.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.upload(actor, "weather.json", "application/json", """
                {"name":"weather","description":"tools","transport":"HTTP",
                 "url":"https://example.com/mcp"}
                """.getBytes(StandardCharsets.UTF_8));

        assertFalse(resource.isDeleted());
        assertEquals(2L, resource.getCurrentVersion());
        assertEquals(com.nexumcraft.platform.mcp.domain.McpReviewStatus.PENDING,
                resource.getReviewStatus());
        assertFalse(resource.isEnabled());
        verify(versionRepository).saveAndFlush(any());
    }

    /**
     * 新资源首次持久化后必须继续使用仓储返回的托管实体，避免第二次插入同一资源。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-31
     */
    @Test
    void usesManagedResourceReturnedByInitialSave() {
        McpResource managedResource = org.mockito.Mockito.mock(McpResource.class);
        UUID managedId = UUID.randomUUID();
        when(resourceRepository.findByPlatformIdAndNormalizedNameForUpdate(
                "platform-a", "weather")).thenReturn(Optional.empty());
        when(resourceRepository.saveAndFlush(any(McpResource.class))).thenReturn(managedResource);
        when(managedResource.getId()).thenReturn(managedId);
        when(managedResource.getPlatformId()).thenReturn("platform-a");
        when(managedResource.getCurrentVersion()).thenReturn(1L);
        when(managedResource.getName()).thenReturn("weather");
        when(managedResource.getDescription()).thenReturn("tools");
        when(managedResource.getTransport()).thenReturn(McpTransportType.HTTP);
        when(managedResource.getReviewStatus())
                .thenReturn(com.nexumcraft.platform.mcp.domain.McpReviewStatus.PENDING);
        when(versionRepository.countByResourceId(any())).thenReturn(0L);
        when(versionRepository.findByResourceIdOrderByVersionDesc(any()))
                .thenReturn(List.of());
        when(revisionRepository.findByPlatformId("platform-a")).thenReturn(Optional.empty());

        service.upload(actor, "weather.json", "application/json", "{\"name\":\"weather\","
                .concat("\"description\":\"tools\",\"transport\":\"HTTP\","
                        + "\"url\":\"https://example.com/mcp\"}")
                .getBytes(StandardCharsets.UTF_8));

        var saves = org.mockito.ArgumentCaptor.forClass(McpResource.class);
        verify(resourceRepository, times(2)).saveAndFlush(saves.capture());
        assertEquals(managedResource, saves.getAllValues().get(1));
        verify(versionRepository).countByResourceId(managedId);
    }

    /** 创建待审核 MCP 资源样本。 */
    private McpResource resource() {
        McpConfig config = new McpConfig("weather", "tools", McpTransportType.HTTP,
                "https://example.com/mcp", Map.of(), "", List.of(), "", Map.of());
        McpResourceDraft draft = new McpResourceDraft(config, "mcp.json", "application/json",
                10, "sha", "{\"name\":\"weather\",\"transport\":\"HTTP\",\"url\":\"https://example.com/mcp\"}");
        return McpResource.create("platform-a", draft);
    }

    /** 创建与资源关联的当前版本样本。 */
    private McpResourceVersion version(McpResource resource) {
        McpConfig config = new McpConfig("weather", "tools", McpTransportType.HTTP,
                "https://example.com/mcp", Map.of(), "", List.of(), "", Map.of());
        McpResourceDraft draft = new McpResourceDraft(config, "mcp.json", "application/json",
                10, "sha", "{\"name\":\"weather\",\"transport\":\"HTTP\",\"url\":\"https://example.com/mcp\"}");
        return McpResourceVersion.create(resource, 1, draft);
    }
}
