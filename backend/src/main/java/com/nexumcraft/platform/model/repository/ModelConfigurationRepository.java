package com.nexumcraft.platform.model.repository;

import com.nexumcraft.platform.model.domain.ModelConfiguration;
import com.nexumcraft.platform.model.domain.ModelType;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import jakarta.persistence.LockModeType;

/**
 * 平台模型配置数据访问接口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public interface ModelConfigurationRepository extends JpaRepository<ModelConfiguration, Long> {
    /**
     * 按平台和筛选条件分页查询模型。
     *
     * @param platformId 平台标识
     * @param keyword 关键字
     * @param type 模型类型
     * @param enabled 启用状态
     * @param pageable 有界分页参数
     * @return 模型分页
     */
    @Query("""
            select model from ModelConfiguration model
            where model.platformId = :platformId
              and (:keyword is null or lower(model.name) like lower(concat('%', :keyword, '%'))
                   or lower(model.model) like lower(concat('%', :keyword, '%'))
                   or lower(model.provider) like lower(concat('%', :keyword, '%')))
              and (:type is null or model.type = :type)
              and (:enabled is null or model.enabled = :enabled)
            order by model.id desc
            """)
    Page<ModelConfiguration> search(
            String platformId, String keyword, ModelType type, Boolean enabled, Pageable pageable);

    /**
     * 按平台和主键查询模型。
     *
     * @param platformId 平台标识
     * @param id 模型主键
     * @return 模型
     */
    Optional<ModelConfiguration> findByPlatformIdAndId(String platformId, Long id);

    /**
     * 按平台和模型标识查询模型。
     *
     * @param platformId 平台标识
     * @param model 模型标识
     * @return 模型
     */
    Optional<ModelConfiguration> findByPlatformIdAndModelIgnoreCase(String platformId, String model);

    /**
     * 锁定当前类型默认模型，保护默认切换事务。
     *
     * @param platformId 平台标识
     * @param type 模型类型
     * @return 当前默认模型
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select model from ModelConfiguration model where model.platformId = :platformId and model.type = :type and model.isDefault = true")
    Optional<ModelConfiguration> findDefaultForUpdate(String platformId, ModelType type);
}
