package com.examportal.common;

import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonValue;

/** An enum whose lowercase {@link #value()} is what the database and the JSON API both use. */
public interface DbEnum {

    @JsonValue
    String value();

    static <E extends Enum<E> & DbEnum> Optional<E> parse(Class<E> type, String value) {
        if (value == null) {
            return Optional.empty();
        }
        String wanted = value.trim().toLowerCase();
        for (E constant : type.getEnumConstants()) {
            if (constant.value().equals(wanted)) {
                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }
}
