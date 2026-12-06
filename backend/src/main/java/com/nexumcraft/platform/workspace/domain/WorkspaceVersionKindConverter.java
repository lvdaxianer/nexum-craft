package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/**
 * 将版本类型映射为数据库约束使用的小写值。
 *
 * @author lvdaxianer@yeah.net
 * @date 2026-12-06
 */
@Converter
public class WorkspaceVersionKindConverter
        implements AttributeConverter<WorkspaceVersionKind, String> {
    @Override
    public String convertToDatabaseColumn(WorkspaceVersionKind kind) {
        return kind == null ? null : kind.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public WorkspaceVersionKind convertToEntityAttribute(String value) {
        return value == null ? null : WorkspaceVersionKind.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
