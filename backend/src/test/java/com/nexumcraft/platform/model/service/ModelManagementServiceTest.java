package com.nexumcraft.platform.model.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.model.repository.ModelConfigurationRepository;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import com.nexumcraft.platform.model.web.ModelQuery;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * 验证模型列表查询参数在 PostgreSQL 参数绑定边界上的归一化行为。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
@ExtendWith(MockitoExtension.class)
class ModelManagementServiceTest {
    @Mock
    private ModelConfigurationRepository repository;

    @Mock
    private ModelAuditService auditService;

    @Mock
    private ModelCredentialCipher credentialCipher;

    @Mock
    private ModelProbeService probeService;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private PlatformTransactionManager transactionManager;

    private ModelManagementService service;

    /**
     * 准备平台模型管理服务。
     */
    @BeforeEach
    void setUp() {
        PlatformProperties platformProperties = new PlatformProperties();
        platformProperties.setPlatformId("test-platform");
        service = new ModelManagementService(
                platformProperties, repository, auditService, new ObjectMapper(),
                credentialCipher, probeService, projectRepository, transactionManager);
    }

    /**
     * 验证未填写关键字时向仓储传递空字符串而不是空参数。
     */
    @Test
    void shouldNormalizeMissingKeywordBeforeRepositorySearch() {
        when(repository.search(
                eq("test-platform"), eq(""), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        service.list(new ModelQuery(null, null, null, null, null));

        verify(repository).search(
                eq("test-platform"), eq(""), isNull(), isNull(), any(Pageable.class));
    }
}
