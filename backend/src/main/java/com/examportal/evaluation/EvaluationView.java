package com.examportal.evaluation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record EvaluationView(Long id, Long bookingId, Long studentId, Long examinerId, BigDecimal totalMarks,
        String remarks, LocalDateTime evaluationDate, EvaluationStatus status, List<ScoreView> scores) {

    public record ScoreView(Long rubricId, BigDecimal marks) {
    }

    public static EvaluationView from(Evaluation evaluation, List<EvaluationScore> scores) {
        return new EvaluationView(evaluation.getId(), evaluation.getBookingId(), evaluation.getStudentId(),
                evaluation.getExaminerId(), evaluation.getTotalMarks(), evaluation.getRemarks(),
                evaluation.getEvaluationDate(), evaluation.getStatus(),
                scores.stream().map(score -> new ScoreView(score.getRubricId(), score.getMarks())).toList());
    }
}
