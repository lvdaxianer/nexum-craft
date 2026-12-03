package com.nexumcraft.platform.model.web;

import com.nexumcraft.platform.model.domain.ModelType;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

/**
 * 模型列表的筛选和分页参数。
 *
 * @param keyword 模型名称、标识或来源关键字
 * @param type 模型类型
 * @param enabled 启用状态
 * @param page 页码
 * @param pageSize 页大小
 * @author lvdaxianer@yeah.net
 * @date 2026-12-03
 */
public record ModelQuery(
        @Size(max = 128) String keyword,
        ModelType type,
        Boolean enabled,
        @Min(1) Integer page,
        @Min(1) @Max(100) Integer pageSize) {
    /**
     * 为缺省分页参数设置平台默认值并清理关键字。
     */
    public ModelQuery {
        keyword = keyword == null || keyword.isBlank() ? null : keyword.trim();
        page = page == null || page < 1 ? 1 : page;
        pageSize = pageSize == null || pageSize < 1 ? 20 : pageSize;
    }
}
