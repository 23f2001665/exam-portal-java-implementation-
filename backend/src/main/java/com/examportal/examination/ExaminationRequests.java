package com.examportal.examination;

import java.math.BigDecimal;

public final class ExaminationRequests {

    private ExaminationRequests() {
    }

    /** Body of both create and update; on update every field is optional. Date-times are {@code YYYY-MM-DD HH:MM}. */
    public record Save(Long courseId, String name, String type, Integer duration, BigDecimal maxMarks,
            String slotCreationStart, String slotCreationEnd, String slotBookingStart, String slotBookingEnd,
            Long examinerId, String instructions) {
    }

    public record ChangeStatus(String status) {
    }

    public record AssignExaminer(Long examinerId) {
    }
}
