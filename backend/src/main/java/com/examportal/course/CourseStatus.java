package com.examportal.course;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum CourseStatus implements DbEnum {
    ACTIVE("active"),
    INACTIVE("inactive");

    private final String value;

    CourseStatus(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<CourseStatus> {
        public JpaConverter() {
            super(CourseStatus.class);
        }
    }
}
