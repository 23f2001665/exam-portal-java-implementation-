package com.examportal.common;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;

/** Normalisation and parsing of loosely-typed request values. */
public final class Inputs {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss]");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm[:ss]");

    private Inputs() {
    }

    /** Trims the value; blank becomes {@code null}. */
    public static String clean(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static String email(String value) {
        String cleaned = clean(value);
        return cleaned == null ? null : cleaned.toLowerCase();
    }

    /** Builds a lower-case {@code LIKE} pattern matching text that contains the value; {@code \\} is the escape. */
    public static String likePattern(String value) {
        String escaped = value.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }

    /** Accepts {@code YYYY-MM-DD HH:MM} and the ISO {@code YYYY-MM-DDTHH:MM[:SS]} form. */
    public static LocalDateTime dateTime(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(cleaned.replace('T', ' '), DATE_TIME).truncatedTo(ChronoUnit.SECONDS);
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("Invalid date-time for " + field + " (expected YYYY-MM-DD HH:MM)");
        }
    }

    public static LocalDate date(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            return null;
        }
        try {
            return LocalDate.parse(cleaned);
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("Invalid date for " + field + " (expected YYYY-MM-DD)");
        }
    }

    public static LocalTime time(String value, String field) {
        String cleaned = clean(value);
        if (cleaned == null) {
            return null;
        }
        try {
            return LocalTime.parse(cleaned, TIME).truncatedTo(ChronoUnit.SECONDS);
        } catch (DateTimeParseException ex) {
            throw ApiException.badRequest("Invalid time for " + field + " (expected HH:MM)");
        }
    }
}
