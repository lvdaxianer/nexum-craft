package com.nexumcraft.platform.project.material.service;

import com.nexumcraft.platform.auth.security.AuthenticatedUser;
import com.nexumcraft.platform.common.api.PageResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialResponse;
import com.nexumcraft.platform.project.material.web.ProjectMaterialSearchResponse;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 面向 AI 工具的项目资料受控访问边界。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-24
 */
@Service
public class ProjectMaterialAiAccessService {
    private final ProjectMaterialService materialService;

    /** 创建 AI 资料访问边界。 */
    public ProjectMaterialAiAccessService(ProjectMaterialService materialService) {
        this.materialService = materialService;
    }

    /** 在当前用户可见项目内搜索正常且允许 AI 读取的资料。 */
    @Transactional(readOnly = true)
    public PageResponse<ProjectMaterialSearchResponse> search(AuthenticatedUser actor,
                                                               UUID projectId, String keyword,
                                                               String groupName, List<String> tags,
                                                               int page, int pageSize) {
        return materialService.searchForAi(actor, projectId, keyword, groupName, tags, page, pageSize);
    }

    /** 读取单篇正常且允许 AI 读取的资料正文。 */
    @Transactional(readOnly = true)
    public ProjectMaterialResponse read(AuthenticatedUser actor, UUID projectId, UUID materialId) {
        return materialService.readForAi(actor, projectId, materialId);
    }
}
