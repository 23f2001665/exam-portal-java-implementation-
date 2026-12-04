package com.examportal.evaluation;

import java.math.BigDecimal;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The marks given for one rubric criterion within an evaluation. */
@Entity
@Table(name = "evaluation_scores")
public class EvaluationScore {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "evaluation_id", nullable = false)
    private Long evaluationId;

    @Column(name = "rubric_id", nullable = false)
    private Long rubricId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal marks;

    protected EvaluationScore() {
    }

    public EvaluationScore(Long evaluationId, Long rubricId, BigDecimal marks) {
        this.evaluationId = evaluationId;
        this.rubricId = rubricId;
        this.marks = marks;
    }

    public Long getEvaluationId() {
        return evaluationId;
    }

    public Long getRubricId() {
        return rubricId;
    }

    public BigDecimal getMarks() {
        return marks;
    }
}
