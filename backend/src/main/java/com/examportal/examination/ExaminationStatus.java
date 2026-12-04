package com.examportal.examination;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum ExaminationStatus implements DbEnum {
    DRAFT("draft"),
    SLOT_CREATION("slot_creation"),
    BOOKING_OPEN("booking_open"),
    CLOSED("closed"),
    COMPLETED("completed");

    private final String value;

    ExaminationStatus(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<ExaminationStatus> {
        public JpaConverter() {
            super(ExaminationStatus.class);
        }
    }
}
