package com.nexumcraft.platform.settings.repository;

import com.nexumcraft.platform.settings.domain.PlatformSetting;
import java.util.UUID;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 平台设置数据访问接口。 */
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, UUID> {
    Optional<PlatformSetting> findByPlatformId(String platformId);
}
