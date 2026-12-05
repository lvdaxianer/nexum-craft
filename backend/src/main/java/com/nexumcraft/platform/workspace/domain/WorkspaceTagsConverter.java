package com.nexumcraft.platform.workspace.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;

/** 将工作区标签以不可见分隔符持久化，避免引入额外关联表。 */
@Converter
public class WorkspaceTagsConverter implements AttributeConverter<List<String>, String> {
    private static final String SEPARATOR = "\u001f";

    @Override
    public String convertToDatabaseColumn(List<String> attribute) {
        return attribute == null ? "" : String.join(SEPARATOR, attribute);
    }

    @Override
    public List<String> convertToEntityAttribute(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(SEPARATOR, -1)).filter(item -> !item.isBlank()).toList();
    }
}
