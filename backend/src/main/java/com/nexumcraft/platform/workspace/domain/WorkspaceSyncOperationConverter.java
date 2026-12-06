package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Locale;

/** 将同步操作映射为数据库小写值。 */
@Converter
public class WorkspaceSyncOperationConverter
        implements AttributeConverter<WorkspaceSyncOperation, String> {
    @Override
    public String convertToDatabaseColumn(WorkspaceSyncOperation value) {
        return value == null ? null : value.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public WorkspaceSyncOperation convertToEntityAttribute(String value) {
        return value == null ? null : WorkspaceSyncOperation.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
