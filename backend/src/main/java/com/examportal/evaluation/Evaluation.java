package com.examportal.evaluation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import com.examportal.common.BaseEntity;

@Entity
@Table(name = "evaluations")
public class Evaluation extends BaseEntity {

    @Column(name = "booking_id", nullable = false)
    private Long bookingId;

    @Column(name = "student_id", nullable = false)
    private Long studentId;

    @Column(name = "examiner_id", nullable = false)
    private Long examinerId;

    @Column(name = "total_marks", precision = 10, scale = 2)
    private BigDecimal totalMarks;

    @Column(columnDefinition = "text")
    private String remarks;

    @Column(name = "evaluation_date")
    private LocalDateTime evaluationDate;

    @Column(nullable = false)
    private EvaluationStatus status = EvaluationStatus.PENDING;

    protected Evaluation() {
    }

    /** Creates a pending evaluation awaiting the examiner. */
    public Evaluation(Long bookingId, Long studentId, Long examinerId) {
        this.bookingId = bookingId;
        this.studentId = studentId;
        this.examinerId = examinerId;
    }

    public void submit(Long examinerId, BigDecimal totalMarks, String remarks, LocalDateTime when) {
        this.examinerId = examinerId;
        this.totalMarks = totalMarks;
        this.remarks = remarks;
        this.evaluationDate = when;
        this.status = EvaluationStatus.SUBMITTED;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public Long getStudentId() {
        return studentId;
    }

    public Long getExaminerId() {
        return examinerId;
    }

    public void setExaminerId(Long examinerId) {
        this.examinerId = examinerId;
    }

    public BigDecimal getTotalMarks() {
        return totalMarks;
    }

    public String getRemarks() {
        return remarks;
    }

    public LocalDateTime getEvaluationDate() {
        return evaluationDate;
    }

    public EvaluationStatus getStatus() {
        return status;
    }
}
