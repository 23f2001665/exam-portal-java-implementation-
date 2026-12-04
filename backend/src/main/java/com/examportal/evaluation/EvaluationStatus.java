package com.examportal.evaluation;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum EvaluationStatus implements DbEnum {
    PENDING("pending"),
    SUBMITTED("submitted");

    private final String value;

    EvaluationStatus(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<EvaluationStatus> {
        public JpaConverter() {
            super(EvaluationStatus.class);
        }
    }
}
