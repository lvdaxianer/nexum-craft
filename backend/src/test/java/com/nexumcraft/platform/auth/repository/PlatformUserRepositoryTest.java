package com.nexumcraft.platform.auth.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nexumcraft.platform.auth.domain.PlatformUser;
import com.nexumcraft.platform.auth.domain.UserStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

/**
 * 验证平台用户仓储的持久化和平台范围用户名唯一约束。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-02
 */
@DataJpaTest
@ActiveProfiles("test")
class PlatformUserRepositoryTest {
    private static final String PLATFORM_ID = "company-demo";
    private static final String OTHER_PLATFORM_ID = "company-other";

    @Autowired
    private PlatformUserRepository repository;

    /**
     * 验证用户实体可以保存并按平台范围查询。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldPersistAndFindUserByPlatformAndUsername() {
        repository.saveAndFlush(newUser("admin"));

        assertThat(repository.findByPlatformIdAndUsername(PLATFORM_ID, "admin"))
                .isPresent();
    }

    /**
     * 验证重复用户名由数据库唯一约束拒绝。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldRejectDuplicateUsernameWithinPlatform() {
        repository.saveAndFlush(newUser("admin"));

        assertThatThrownBy(() -> repository.saveAndFlush(newUser("admin")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    /**
     * 验证相同登录名可以在不同平台范围内独立存在。
     *
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    @Test
    void shouldAllowSameUsernameAcrossPlatforms() {
        repository.saveAndFlush(newUser(PLATFORM_ID, "admin"));
        repository.saveAndFlush(newUser(OTHER_PLATFORM_ID, "admin"));

        assertThat(repository.findByPlatformIdAndUsername(OTHER_PLATFORM_ID, "admin"))
                .isPresent();
    }

    /**
     * 创建测试用户。
     *
     * @param username 用户名
     * @return 测试用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private PlatformUser newUser(String username) {
        return newUser(PLATFORM_ID, username);
    }

    /**
     * 创建指定平台范围内的测试用户。
     *
     * @param platformId 平台标识
     * @param username 用户名
     * @return 测试用户
     * @author lvdaxianer@yeah.net
     * @date 2026-12-02
     */
    private PlatformUser newUser(String platformId, String username) {
        return new PlatformUser(
                platformId, username, "hash", "测试用户", null, UserStatus.ENABLED);
    }
}
