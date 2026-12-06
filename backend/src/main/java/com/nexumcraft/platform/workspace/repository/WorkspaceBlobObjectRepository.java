package com.nexumcraft.platform.workspace.repository;

import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObject;
import com.nexumcraft.platform.workspace.domain.WorkspaceBlobObjectId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** 工作区 blob 元数据持久化接口。 */
public interface WorkspaceBlobObjectRepository
        extends JpaRepository<WorkspaceBlobObject, WorkspaceBlobObjectId> {
    List<WorkspaceBlobObject> findByPlatformIdAndRefCountOrderByUpdatedAtAsc(
            String platformId, int refCount);
}
