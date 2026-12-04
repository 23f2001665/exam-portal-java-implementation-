package com.examportal.booking;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum BookingStatus implements DbEnum {
    BOOKED("booked"),
    CANCELLED("cancelled"),
    COMPLETED("completed");

    private final String value;

    BookingStatus(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<BookingStatus> {
        public JpaConverter() {
            super(BookingStatus.class);
        }
    }
}
