package com.examportal.rubric;

import java.math.BigDecimal;

/** Body of both create and update; on update every field is optional and {@code examinationId} is ignored. */
public record RubricRequest(Long examinationId, String criterionName, BigDecimal maxMarks, BigDecimal weightage,
        String description) {
}
