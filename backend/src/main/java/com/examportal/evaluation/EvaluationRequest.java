package com.examportal.evaluation;

import java.math.BigDecimal;
import java.util.List;

/**
 * When the examination has rubrics, {@code scores} must hold one entry per criterion and the total
 * is their sum. Without rubrics, {@code totalMarks} is used.
 */
public record EvaluationRequest(Long bookingId, BigDecimal totalMarks, String remarks, List<Score> scores) {

    public record Score(Long rubricId, BigDecimal marks) {
    }
}
