package com.examportal.common;

import jakarta.persistence.AttributeConverter;

public abstract class DbEnumConverter<E extends Enum<E> & DbEnum> implements AttributeConverter<E, String> {

    private final Class<E> type;

    protected DbEnumConverter(Class<E> type) {
        this.type = type;
    }

    @Override
    public String convertToDatabaseColumn(E attribute) {
        return attribute == null ? null : attribute.value();
    }

    @Override
    public E convertToEntityAttribute(String dbData) {
        if (dbData == null) {
            return null;
        }
        return DbEnum.parse(type, dbData)
                .orElseThrow(() -> new IllegalStateException("Unknown " + type.getSimpleName() + " value: " + dbData));
    }
}
