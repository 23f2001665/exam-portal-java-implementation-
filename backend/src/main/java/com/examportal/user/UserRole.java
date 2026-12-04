package com.examportal.user;

import jakarta.persistence.Converter;

import com.examportal.common.DbEnum;
import com.examportal.common.DbEnumConverter;

public enum UserRole implements DbEnum {
    ADMIN("admin"),
    EXAMINER("examiner"),
    STUDENT("student");

    private final String value;

    UserRole(String value) {
        this.value = value;
    }

    @Override
    public String value() {
        return value;
    }

    public String authority() {
        return "ROLE_" + name();
    }

    @Converter(autoApply = true)
    public static class JpaConverter extends DbEnumConverter<UserRole> {
        public JpaConverter() {
            super(UserRole.class);
        }
    }
}
