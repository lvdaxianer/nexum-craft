package com.nexumcraft.platform.article.sharing.repository;

import com.nexumcraft.platform.article.sharing.domain.ArticleShare;
import com.nexumcraft.platform.article.sharing.domain.ArticleShareScopeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * 文章分享记录持久化端口。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-28
 */
public interface ArticleShareRepository extends JpaRepository<ArticleShare, UUID> {
    /**
     * 通过令牌摘要查找分享记录。
     *
     * @param platformId 平台标识
     * @param tokenDigest 令牌摘要
     * @return 匹配的分享记录
     */
    Optional<ArticleShare> findByPlatformIdAndTokenDigest(String platformId, String tokenDigest);

    /**
     * 查询当前作用域的分享记录，供管理抽屉分页使用。
     *
     * @param platformId 平台标识
     * @param scopeType 作用域类型
     * @param scopeId 作用域标识
     * @return 按创建时间倒序排列的分享记录
     */
    Page<ArticleShare> findByPlatformIdAndScopeTypeAndScopeIdOrderByCreatedAtDesc(
            String platformId, ArticleShareScopeType scopeType, UUID scopeId, Pageable pageable);

    /** 按作用域、路径和幂等键查找重复请求。 */
    Optional<ArticleShare> findFirstByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndIdempotencyKeyOrderByCreatedAtDesc(
            String platformId, ArticleShareScopeType scopeType, UUID scopeId, String sourcePath,
            String idempotencyKey);

    /** 按作用域查找指定分享记录。 */
    Optional<ArticleShare> findByPlatformIdAndScopeTypeAndScopeIdAndId(
            String platformId, ArticleShareScopeType scopeType, UUID scopeId, UUID id);

    /**
     * 按作用域、源文件摘要和幂等键查找既有分享。
     *
     * @param platformId 平台标识
     * @param scopeType 作用域类型
     * @param scopeId 作用域标识
     * @param sourcePath 源文件路径
     * @param contentHash 正文摘要
     * @param idempotencyKey 幂等键
     * @return 匹配的既有分享记录
     */
    Optional<ArticleShare> findByPlatformIdAndScopeTypeAndScopeIdAndSourcePathAndContentHashAndIdempotencyKey(
            String platformId, ArticleShareScopeType scopeType, UUID scopeId, String sourcePath,
            String contentHash, String idempotencyKey);
}
