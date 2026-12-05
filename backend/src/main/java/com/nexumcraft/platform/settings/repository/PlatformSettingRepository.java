package com.nexumcraft.platform.settings.repository;

import com.nexumcraft.platform.settings.domain.PlatformSetting;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** 平台设置数据访问接口。 */
public interface PlatformSettingRepository extends JpaRepository<PlatformSetting, Long> {
    Optional<PlatformSetting> findByPlatformId(String platformId);
}
