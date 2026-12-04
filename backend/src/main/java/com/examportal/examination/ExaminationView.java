package com.examportal.examination;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExaminationView(Long id, Long courseId, String name, ExaminationType type, int duration,
        BigDecimal maxMarks, ExaminationStatus status, Long examinerId, boolean resultsPublished,
        LocalDateTime slotCreationStart, LocalDateTime slotCreationEnd, LocalDateTime slotBookingStart,
        LocalDateTime slotBookingEnd, String instructions)
        implements Serializable {

    public static ExaminationView from(Examination exam) {
        return new ExaminationView(exam.getId(), exam.getCourseId(), exam.getName(), exam.getType(),
                exam.getDuration(), exam.getMaxMarks(), exam.getStatus(), exam.getExaminerId(),
                exam.isResultsPublished(), exam.getSlotCreationStart(), exam.getSlotCreationEnd(),
                exam.getSlotBookingStart(), exam.getSlotBookingEnd(), exam.getInstructions());
    }
}
