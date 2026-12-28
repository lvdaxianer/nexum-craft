package com.nexumcraft.platform.prompt.repository;

import com.nexumcraft.platform.prompt.domain.PromptVersion;
import java.util.Optional;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Prompt 不可变版本持久化端口。 */
public interface PromptVersionRepository extends JpaRepository<PromptVersion, UUID> {
    /** 按当前列表中的 Prompt ID 批量读取版本，调用方在内存中选择当前版本。 */
    List<PromptVersion> findByPromptIdIn(Collection<UUID> promptIds);
    /** 按 Prompt 和版本号读取正文快照。 */
    Optional<PromptVersion> findByPromptIdAndVersion(UUID promptId, int version);

    /** 按版本号倒序分页读取 Prompt 版本历史。 */
    Page<PromptVersion> findByPromptIdOrderByVersionDesc(UUID promptId, Pageable pageable);

    /** 读取 Prompt 已保存的最大版本号。 */
    @Query("select coalesce(max(version.version), 0) from PromptVersion version "
            + "where version.promptId = :promptId")
    int findMaxVersionByPromptId(UUID promptId);
}
