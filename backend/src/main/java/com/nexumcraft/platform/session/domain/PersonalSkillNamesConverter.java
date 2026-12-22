package com.nexumcraft.platform.session.domain;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.util.Arrays;
import java.util.List;

/** 将会话个人 Skill 名称快照以不可见分隔符持久化。 */
@Converter
public class PersonalSkillNamesConverter implements AttributeConverter<List<String>, String> {
    private static final String SEPARATOR = "\u001f";

    @Override
    public String convertToDatabaseColumn(List<String> attribute) {
        return attribute == null ? "" : String.join(SEPARATOR, attribute);
    }

    @Override
    public List<String> convertToEntityAttribute(String value) {
        if (value == null || value.isBlank()) return List.of();
        return Arrays.stream(value.split(SEPARATOR, -1))
                .filter(item -> !item.isBlank())
                .distinct()
                .toList();
    }
}
