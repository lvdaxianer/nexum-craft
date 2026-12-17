package com.nexumcraft.platform.project.service;

import com.nexumcraft.platform.auth.config.AuthProperties;
import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.repository.PlatformUserRepository;
import com.nexumcraft.platform.common.config.PlatformProperties;
import com.nexumcraft.platform.project.repository.ProjectRepository;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

/** 启动后将历史项目安全归属到内置平台管理员。 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class ProjectOwnershipBackfillService implements ApplicationRunner {
    private final ProjectRepository projectRepository;
    private final PlatformUserRepository userRepository;
    private final AuthProperties authProperties;
    private final PlatformProperties platformProperties;

    public ProjectOwnershipBackfillService(
            ProjectRepository projectRepository,
            PlatformUserRepository userRepository,
            AuthProperties authProperties,
            PlatformProperties platformProperties) {
        this.projectRepository = projectRepository;
        this.userRepository = userRepository;
        this.authProperties = authProperties;
        this.platformProperties = platformProperties;
    }

    /**
     * 应用启动后执行一次历史项目归属回填。
     *
     * @param arguments 应用启动参数
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Override
    @Transactional
    public void run(ApplicationArguments arguments) {
        backfillIfAdminExists();
    }

    /**
     * 管理员已由前置启动器创建时，补齐当前平台的无主项目。
     *
     * @return 被补齐的项目数量
     * @author lvdaxianer@yeah.net
     * @date 2026-12-17
     */
    @Transactional
    public int backfillIfAdminExists() {
        String username = authProperties.getAdmin().getUsername();
        if (!StringUtils.hasText(username)) {
            return 0;
        }
        PlatformUser admin = userRepository.findByPlatformIdAndUsername(
                        platformProperties.getPlatformId(), username)
                .orElse(null);
        if (admin == null) {
            return 0;
        }
        return projectRepository.claimUnownedByPlatformId(
                platformProperties.getPlatformId(), admin.getId());
    }
}
