package com.examportal.slot;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum SlotStatus implements DbEnum {
    AVAILABLE("available"),
    FULL("full"),
    CANCELLED("cancelled"),
    COMPLETED("completed");

    private final String value;

    SlotStatus(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<SlotStatus> {
        public JpaConverter() {
            super(SlotStatus.class);
        }
    }
}
