package com.nexumcraft.platform.audit.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.nexumcraft.platform.audit.domain.AuditEvent;
import com.nexumcraft.platform.audit.domain.AuditLog;
import com.nexumcraft.platform.audit.domain.AuditType;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

/** 验证审计仓储的类型筛选和平台隔离查询。 */
@SpringBootTest
@ActiveProfiles("test")
class AuditLogRepositoryQueryTest {
    private static final String PLATFORM_ID = "company-demo";

    @Autowired
    private AuditLogRepository repository;

    @BeforeEach
    void clean() {
        repository.deleteAll();
    }

    @Test
    void shouldFilterByTypeAndPlatform() {
        repository.saveAllAndFlush(List.of(
                event(PLATFORM_ID, AuditType.LOGIN, "登录"),
                event(PLATFORM_ID, AuditType.OPERATION, "创建工作区"),
                event("other-platform", AuditType.LOGIN, "其他平台登录")));

        Page<AuditLog> loginPage = repository.search(
                PLATFORM_ID, "", "", AuditType.LOGIN, PageRequest.of(0, 20));
        Page<AuditLog> allPage = repository.search(
                PLATFORM_ID, "", "", null, PageRequest.of(0, 20));

        assertThat(loginPage.getContent()).hasSize(1)
                .allMatch(entry -> entry.getAuditType() == AuditType.LOGIN);
        assertThat(allPage.getTotalElements()).isEqualTo(2);
    }

    private AuditLog event(String platformId, AuditType type, String label) {
        return new AuditLog(platformId, new AuditEvent(
                type, null, "admin", type == AuditType.LOGIN ? "LOGIN" : "WORKSPACE_CREATED",
                label, type == AuditType.LOGIN ? "ACCOUNT" : "WORKSPACE",
                type == AuditType.LOGIN ? "账号" : "工作区", "target-1", "主线开发", "SUCCESS",
                "trace-1", "127.0.0.1", "Browser/1.0", ""));
    }
}
