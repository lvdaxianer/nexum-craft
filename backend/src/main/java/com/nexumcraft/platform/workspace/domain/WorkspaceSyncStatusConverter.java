package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/** 将同步状态映射为数据库小写值。 */
@Converter
public class WorkspaceSyncStatusConverter
        implements AttributeConverter<WorkspaceSyncStatus, String> {
    @Override
    public String convertToDatabaseColumn(WorkspaceSyncStatus value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public WorkspaceSyncStatus convertToEntityAttribute(String value) {
        return value == null ? null : WorkspaceSyncStatus.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
