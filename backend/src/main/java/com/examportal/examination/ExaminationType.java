package com.examportal.examination;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum ExaminationType implements DbEnum {
    VIVA("viva"),
    PRACTICAL("practical"),
    PROJECT_DEMO("project_demo"),
    ASSESSMENT("assessment");

    private final String value;

    ExaminationType(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<ExaminationType> {
        public JpaConverter() {
            super(ExaminationType.class);
        }
    }
}
