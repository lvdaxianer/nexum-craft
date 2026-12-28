package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObjectId;
import java.time.Instant;
import java.util.List;
import java.util.Collection;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.JpaRepository;
import jakarta.persistence.LockModeType;

/** 工作区 blob 元数据持久化接口。 */
public interface WorkspaceBlobObjectRepository
        extends JpaRepository<WorkspaceBlobObject, WorkspaceBlobObjectId> {
    /** 按平台和摘要批量读取 blob 元数据。 */
    List<WorkspaceBlobObject> findByPlatformIdAndHashIn(String platformId, Collection<String> hashes);

    List<WorkspaceBlobObject> findByPlatformIdAndRefCountOrderByUpdatedAtAsc(
            String platformId, int refCount);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    List<WorkspaceBlobObject> findByPlatformIdAndRefCountAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            String platformId, int refCount, Instant cutoff, Pageable pageable);
}
